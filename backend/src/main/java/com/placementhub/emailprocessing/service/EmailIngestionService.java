package com.placementhub.emailprocessing.service;

import com.placementhub.ai.model.EmailCategory;
import com.placementhub.ai.model.EmailContent;
import com.placementhub.ai.model.ExtractionOutcome;
import com.placementhub.ai.model.ValidatedFollowUp;
import com.placementhub.ai.model.ValidatedOpportunity;
import com.placementhub.opportunity.dto.FollowUp;
import com.placementhub.ai.service.ExtractionService;
import com.placementhub.common.error.Errors;
import com.placementhub.common.ratelimit.FixedWindowRateLimiter;
import com.placementhub.emailprocessing.config.EmailProperties;
import com.placementhub.emailprocessing.domain.EmailOrigin;
import com.placementhub.emailprocessing.domain.SourceEmail;
import com.placementhub.emailprocessing.dto.EmailDtos.EmailDetail;
import com.placementhub.emailprocessing.dto.EmailDtos.EmailSummary;
import com.placementhub.emailprocessing.dto.EmailDtos.IngestionResult;
import com.placementhub.emailprocessing.dto.EmailDtos.Issue;
import com.placementhub.emailprocessing.dto.EmailDtos.PasteRequest;
import com.placementhub.emailprocessing.repository.SourceEmailRepository;
import com.placementhub.opportunity.domain.EmploymentType;
import com.placementhub.opportunity.dto.OpportunityDraft;
import com.placementhub.opportunity.dto.OpportunityDtos.OpportunityRef;
import com.placementhub.opportunity.service.OpportunityService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The email-processing pipeline for pasted emails (docs/INTEGRATIONS.md §2):
 * normalize → de-duplicate → classify + extract + validate (AI module) → create or match
 * opportunities (opportunity module) → eligibility (via events). Gmail sync will feed the
 * same pipeline later.
 *
 * <p>Runs synchronously: the rule-based reader takes milliseconds. When a slow remote
 * provider is added, extraction moves to a background job and paste returns 202.
 */
@Service
public class EmailIngestionService {

    private static final Map<EmailCategory, FollowUp.Kind> FOLLOW_UP_KINDS = Map.of(
            EmailCategory.SHORTLIST, FollowUp.Kind.SHORTLIST,
            EmailCategory.ONLINE_ASSESSMENT, FollowUp.Kind.ONLINE_ASSESSMENT,
            EmailCategory.INTERVIEW_SCHEDULE, FollowUp.Kind.INTERVIEW_SCHEDULE,
            EmailCategory.RESULT, FollowUp.Kind.RESULT,
            EmailCategory.DEADLINE_CHANGE, FollowUp.Kind.DEADLINE_CHANGE,
            EmailCategory.CANCELLATION, FollowUp.Kind.CANCELLATION);

    private final SourceEmailRepository emails;
    private final ExtractionService extraction;
    private final OpportunityService opportunities;
    private final EmailProperties properties;
    private final FixedWindowRateLimiter pasteLimiter;
    private final Clock clock;

    public EmailIngestionService(SourceEmailRepository emails, ExtractionService extraction,
            OpportunityService opportunities, EmailProperties properties, Clock clock) {
        this.emails = emails;
        this.extraction = extraction;
        this.opportunities = opportunities;
        this.properties = properties;
        this.clock = clock;
        this.pasteLimiter = new FixedWindowRateLimiter(properties.pastePerHour(), 3_600_000L, clock);
    }

    @Transactional
    public IngestionResult paste(Long userId, PasteRequest request) {
        long retryAfter = pasteLimiter.tryAcquire("paste:" + userId);
        if (retryAfter > 0) {
            throw new Errors.TooManyRequests(retryAfter);
        }
        String body = EmailTextNormalizer.normalize(request.body());
        if (body.length() > properties.maxBodyChars()) {
            throw new Errors.InvalidInput("body", "is too long; paste one email at a time");
        }
        if (body.length() < 20) {
            throw new Errors.InvalidInput("body", "paste the full text of the email (at least 20 characters)");
        }
        String subject = oneLine(request.subject(), 500);
        String sender = oneLine(request.sender(), 320);
        boolean sample = Boolean.TRUE.equals(request.sample());
        String hash = contentHash(subject, body);

        Optional<SourceEmail> existing = emails.findFirstByUserIdAndContentHashOrderByIdAsc(userId, hash);
        if (existing.isPresent()) {
            SourceEmail email = existing.get();
            return new IngestionResult(email.getPublicId(), email.getProcessingStatus(), email.getClassification(), true,
                    "You've already added this email.", opportunities.forEmail(userId, email.getId()), List.of());
        }

        Instant now = clock.instant();
        SourceEmail email = emails.save(SourceEmail.received(userId, sample ? EmailOrigin.SYNTHETIC : EmailOrigin.PASTE,
                sender, subject, body, hash, now));
        ExtractionOutcome outcome = extraction.run(email.getId(), new EmailContent(subject, sender, body, now));
        List<Issue> issues = outcome.issues().stream().map(Issue::from).toList();

        if (outcome.failed()) {
            email.markFailed("The email reader failed on this email.");
            return result(email, false, "The email reader failed. Please try again in a minute.", List.of(), issues);
        }
        EmailCategory category = outcome.category();
        email.classified(category);
        OpportunityDraft.Source source = new OpportunityDraft.Source(email.getId(), email.getPublicId(), subject, now);
        if (category.isFollowUp()) {
            FollowUp.Result applied = opportunities.applyFollowUp(userId, source, toFollowUp(category, subject, body,
                    outcome.followUp()));
            if (applied.handled()) {
                email.markExtracted();
            } else {
                email.markNeedsReview(applied.message());
            }
            return result(email, false, applied.message(),
                    applied.opportunity() == null ? List.of() : List.of(applied.opportunity()), issues);
        }
        if (!category.announcesOpportunity()) {
            email.markSkipped("Not a placement announcement.");
            return result(email, false, "This doesn't look like a placement announcement, so nothing was created.",
                    List.of(), issues);
        }

        List<OpportunityRef> refs = new ArrayList<>();
        for (ValidatedOpportunity validated : outcome.opportunities()) {
            refs.add(opportunities.createFromEmail(userId, source, toDraft(validated), sample));
        }
        if (refs.isEmpty()) {
            email.markNeedsReview("No company name was found.");
            return result(email, false, "This looks like a placement email, but no company name was found, so nothing "
                    + "was created.", refs, issues);
        }
        email.markExtracted();
        long created = refs.stream().filter(OpportunityRef::created).count();
        String message = created == 0
                ? "You already have " + (refs.size() == 1 ? "this opportunity" : "these opportunities") + "; the email was linked."
                : "Found " + created + (created == 1 ? " new opportunity." : " new opportunities.");
        return result(email, false, message, refs, issues);
    }

    @Transactional(readOnly = true)
    public List<EmailSummary> list(Long userId) {
        return emails.findByUserIdOrderByReceivedAtDescIdDesc(userId, PageRequest.of(0, 100)).stream()
                .map(EmailSummary::from).toList();
    }

    /** @throws Errors.NotFound also for another student's email */
    @Transactional(readOnly = true)
    public EmailDetail detail(Long userId, String publicId) {
        SourceEmail email = emails.findByUserIdAndPublicId(userId, publicId)
                .orElseThrow(() -> new Errors.NotFound("No such email."));
        var run = extraction.latestRun(email.getId());
        String readBy = run.map(r -> r.provider() + " (" + r.rulesVersion() + ")").orElse(null);
        List<Issue> issues = run.map(r -> r.issues().stream().map(Issue::from).toList()).orElse(List.of());
        return new EmailDetail(EmailSummary.from(email), email.getBodyText(), readBy, issues,
                opportunities.forEmail(userId, email.getId()));
    }

    private static IngestionResult result(SourceEmail email, boolean duplicate, String message, List<OpportunityRef> refs,
            List<Issue> issues) {
        return new IngestionResult(email.getPublicId(), email.getProcessingStatus(), email.getClassification(), duplicate,
                message, refs, issues);
    }

    private static FollowUp toFollowUp(EmailCategory category, String subject, String body, ValidatedFollowUp validated) {
        String text = (subject == null ? "" : subject) + "\n" + body;
        return validated == null
                ? new FollowUp(FOLLOW_UP_KINDS.get(category), text, null, false, false)
                : new FollowUp(FOLLOW_UP_KINDS.get(category), text, validated.newDeadline(), validated.deadlineTimeStated(),
                        validated.deadlineTimezoneStated());
    }

    private static OpportunityDraft toDraft(ValidatedOpportunity v) {
        return new OpportunityDraft(v.companyName(), v.companyWebsite(), v.jobTitle(),
                v.employmentType() == null ? null : EmploymentType.valueOf(v.employmentType().name()),
                v.ctcPaise(), v.stipendMonthlyPaise(), v.compensationRaw(), v.minCgpa(), v.minClass10Pct(),
                v.minClass12Pct(), v.maxActiveBacklogs(), v.maxHistoricalBacklogs(), v.eligibleBranchesRaw(),
                v.gradYears(), v.mandatorySkills(), v.preferredSkills(), v.registrationDeadline(), v.deadlineTimeStated(),
                v.deadlineTimezoneStated(), v.registrationUrl(), v.bondDetails(), v.extraConditions(), v.evidence());
    }

    private static String oneLine(String value, int max) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = EmailTextNormalizer.clean(value).replaceAll("\\s+", " ");
        return clean.length() <= max ? clean : clean.substring(0, max);
    }

    /** Same text pasted twice (or forwarded, re-spaced) hashes the same. */
    static String contentHash(String subject, String body) {
        String canonical = ((subject == null ? "" : subject) + "\n" + body).toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available", e);
        }
    }
}
