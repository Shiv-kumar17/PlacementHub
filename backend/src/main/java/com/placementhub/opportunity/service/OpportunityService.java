package com.placementhub.opportunity.service;

import com.placementhub.catalog.domain.SkillNames;
import com.placementhub.catalog.dto.BranchResponse;
import com.placementhub.catalog.dto.SkillView;
import com.placementhub.catalog.service.BranchMatcher;
import com.placementhub.catalog.service.CatalogService;
import com.placementhub.common.error.Errors;
import com.placementhub.common.money.Money;
import com.placementhub.company.dto.CompanyView;
import com.placementhub.company.service.CompanyService;
import com.placementhub.opportunity.domain.Opportunity;
import com.placementhub.opportunity.domain.OpportunityEvent;
import com.placementhub.opportunity.domain.OpportunityStatus;
import com.placementhub.opportunity.dto.FollowUp;
import com.placementhub.opportunity.dto.OpportunityDtos.HistoryItem;
import com.placementhub.opportunity.repository.OpportunityEventRepository;
import com.placementhub.opportunity.repository.OpportunityOverrideRepository;
import java.time.format.DateTimeFormatter;
import com.placementhub.opportunity.domain.RequiredSkill;
import com.placementhub.opportunity.domain.SourceLink;
import com.placementhub.opportunity.dto.OpportunityDraft;
import com.placementhub.opportunity.dto.OpportunityDtos.BranchRef;
import com.placementhub.opportunity.dto.OpportunityDtos.CompanyRef;
import com.placementhub.opportunity.dto.OpportunityDtos.Detail;
import com.placementhub.opportunity.dto.OpportunityDtos.OpportunityRef;
import com.placementhub.opportunity.dto.OpportunityDtos.Requirements;
import com.placementhub.opportunity.dto.OpportunityDtos.RequirementsView;
import com.placementhub.opportunity.dto.OpportunityDtos.SkillNeed;
import com.placementhub.opportunity.dto.OpportunityDtos.Source;
import com.placementhub.opportunity.dto.OpportunityDtos.Summary;
import com.placementhub.opportunity.event.OpportunityRequirementsChanged;
import com.placementhub.opportunity.repository.OpportunityRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The opportunity module's facade: create opportunities from validated email facts, match
 * repeats, and serve the student's list. Every read is scoped by the caller's user id.
 */
@Service
public class OpportunityService {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final int MAX_EVIDENCE_FIELD = 40;
    private static final int MAX_QUOTE = 500;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH).withZone(INDIA);
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH).withZone(INDIA);

    private final OpportunityRepository repository;
    private final OpportunityEventRepository history;
    private final OpportunityOverrideRepository overrides;
    private final CompanyService companyService;
    private final CatalogService catalogService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public OpportunityService(OpportunityRepository repository, OpportunityEventRepository history,
            OpportunityOverrideRepository overrides, CompanyService companyService, CatalogService catalogService,
            ApplicationEventPublisher events, Clock clock) {
        this.repository = repository;
        this.history = history;
        this.overrides = overrides;
        this.companyService = companyService;
        this.catalogService = catalogService;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Creates the opportunity, or links the email to the one the student already has for the
     * same company, role and drive month (FR-3.6 dedupe). A matching email changes nothing:
     * changes come only from follow-ups ({@link #applyFollowUp}) or the student's corrections.
     */
    @Transactional
    public OpportunityRef createFromEmail(Long userId, OpportunityDraft.Source source, OpportunityDraft draft, boolean demo) {
        CompanyView company = companyService.findOrCreate(draft.companyName(), draft.companyWebsite(), demo);
        String role = normalizeRole(draft.title());
        Instant driveDate = draft.registrationDeadline() != null ? draft.registrationDeadline() : source.receivedAt();
        String window = YearMonth.from(driveDate.atZone(INDIA)).toString();
        Instant now = clock.instant();

        Optional<Opportunity> existing = repository.findByUserIdAndCompanyIdAndNormalizedRoleAndDriveWindowKey(
                userId, company.id(), role, window);
        if (existing.isPresent()) {
            Opportunity o = existing.get();
            o.linkSource(link(source, SourceLink.Relation.DUPLICATE, now));
            return new OpportunityRef(o.getPublicId(), company.name(), o.getTitle(), false, null);
        }

        Opportunity o = Opportunity.create(userId, company.id(), draft.title(), role, window, demo);
        o.setOffer(draft.employmentType(), draft.ctcPaise(), draft.stipendMonthlyPaise(), draft.compensationRaw(),
                draft.bondDetails());
        o.setRegistration(draft.registrationDeadline(), draft.deadlineTimeStated(), draft.deadlineTimezoneStated(),
                draft.registrationUrl());
        BranchMatcher.Match branches = BranchMatcher.match(draft.eligibleBranchesRaw());
        o.setRequirements(draft.minCgpa(), draft.minClass10Pct(), draft.minClass12Pct(), draft.maxActiveBacklogs(),
                draft.maxHistoricalBacklogs(), branches.allBranches(), branches.codes(), branches.unmatched(),
                draft.gradYears() == null ? List.of() : draft.gradYears(), draft.extraConditions());
        o.setSkills(buildSkills(draft.mandatorySkills(), draft.preferredSkills()));
        o.setEvidence(evidence(draft.evidence()));
        o.linkSource(link(source, SourceLink.Relation.CREATED, now));
        o = repository.save(o);

        events.publishEvent(new OpportunityRequirementsChanged(userId, o.getId()));
        return new OpportunityRef(o.getPublicId(), company.name(), o.getTitle(), true, null);
    }

    // ---------------------------------------------------------------- follow-ups
    /**
     * Applies a follow-up email (FR-3.6) to exactly one of the student's opportunities, as a
     * recorded change event. Matching is deterministic, with no AI: the email must name one of
     * the student's companies, and if the student has several drives with that company, the role
     * must be named too. Anything ambiguous changes nothing and is left for the student to review.
     */
    @Transactional
    public FollowUp.Result applyFollowUp(Long userId, OpportunityDraft.Source source, FollowUp followUp) {
        List<Opportunity> mine = repository.findByUserId(userId);
        Map<Long, CompanyView> companies = companyService.findByIds(
                mine.stream().map(Opportunity::getCompanyId).collect(Collectors.toSet()));
        String text = " " + CompanyService.normalizeText(followUp.text()) + " ";

        List<CompanyView> named = companies.values().stream()
                .filter(c -> {
                    String name = CompanyService.normalize(c.name());
                    return !name.isEmpty() && text.contains(" " + name + " ");
                })
                .toList();
        if (named.isEmpty()) {
            return new FollowUp.Result(FollowUp.Outcome.NO_MATCH, null, "This looks like " + describe(followUp.kind())
                    + ", but it doesn't name any company in your opportunities, so nothing was changed.");
        }
        if (named.size() > 1) {
            return new FollowUp.Result(FollowUp.Outcome.AMBIGUOUS, null, "This email names more than one of your companies ("
                    + named.stream().map(CompanyView::name).sorted().collect(Collectors.joining(", "))
                    + "), so nothing was changed.");
        }
        CompanyView company = named.get(0);
        List<Opportunity> candidates = mine.stream().filter(o -> o.getCompanyId().equals(company.id())).toList();
        if (candidates.size() > 1) {
            List<Opportunity> byRole = candidates.stream()
                    .filter(o -> !o.getNormalizedRole().isEmpty() && text.contains(" " + o.getNormalizedRole() + " "))
                    .toList();
            if (byRole.size() != 1) {
                return new FollowUp.Result(FollowUp.Outcome.AMBIGUOUS, null, "You have " + candidates.size() + " "
                        + company.name() + " opportunities and this email doesn't say which role, so nothing was changed.");
            }
            candidates = byRole;
        }
        return apply(candidates.get(0), company, source, followUp);
    }

    private FollowUp.Result apply(Opportunity o, CompanyView company, OpportunityDraft.Source source, FollowUp followUp) {
        Instant now = clock.instant();
        String name = company.name() + (o.getTitle() == null ? "" : " – " + o.getTitle());
        switch (followUp.kind()) {
            case DEADLINE_CHANGE -> {
                if (followUp.newDeadline() == null) {
                    o.linkSource(link(source, SourceLink.Relation.OTHER, now));
                    return result(FollowUp.Outcome.MISSING_DATE, o, company, null, "This says the deadline for " + name
                            + " changed, but the new date couldn't be read, so the deadline wasn't changed.");
                }
                if (followUp.newDeadline().equals(o.getRegistrationDeadline())) {
                    o.linkSource(link(source, SourceLink.Relation.OTHER, now));
                    return result(FollowUp.Outcome.ALREADY, o, company, null, "The deadline for " + name + " is already "
                            + formatDeadline(followUp.newDeadline(), followUp.deadlineTimeStated()) + ".");
                }
                if (overrides.existsByOpportunityIdAndFieldPath(o.getId(), "registrationDeadline")) {
                    // FR-3.5: the student's own correction is never overwritten by a later email.
                    o.linkSource(link(source, SourceLink.Relation.OTHER, now));
                    return result(FollowUp.Outcome.KEPT_CORRECTION, o, company, "Your correction kept", "You set the deadline for "
                            + name + " yourself, so the date in this email ("
                            + formatDeadline(followUp.newDeadline(), followUp.deadlineTimeStated()) + ") wasn't applied.");
                }
                Instant old = o.getRegistrationDeadline();
                o.changeDeadline(followUp.newDeadline(), followUp.deadlineTimeStated(), followUp.deadlineTimezoneStated());
                o.linkSource(link(source, SourceLink.Relation.UPDATED_DEADLINE, now));
                record(o, OpportunityEvent.Type.DEADLINE_CHANGED, old == null ? null : old.toString(),
                        followUp.newDeadline().toString(), source, now);
                return result(FollowUp.Outcome.APPLIED, o, company, "Deadline updated", "Updated the deadline for " + name
                        + " to " + formatDeadline(followUp.newDeadline(), followUp.deadlineTimeStated()) + ".");
            }
            case CANCELLATION -> {
                if (o.getStatus() == OpportunityStatus.CANCELLED) {
                    o.linkSource(link(source, SourceLink.Relation.OTHER, now));
                    return result(FollowUp.Outcome.ALREADY, o, company, null, name + " was already marked as cancelled.");
                }
                if (overrides.existsByOpportunityIdAndFieldPath(o.getId(), "status")) {
                    o.linkSource(link(source, SourceLink.Relation.OTHER, now));
                    return result(FollowUp.Outcome.KEPT_CORRECTION, o, company, "Your correction kept", "You set the status of "
                            + name + " yourself, so this email didn't mark it cancelled. Change it on the opportunity page "
                            + "if the drive really is off.");
                }
                String old = o.getStatus().name();
                o.cancel();
                o.linkSource(link(source, SourceLink.Relation.CANCELLED, now));
                record(o, OpportunityEvent.Type.CANCELLED, old, OpportunityStatus.CANCELLED.name(), source, now);
                return result(FollowUp.Outcome.APPLIED, o, company, "Marked cancelled", "Marked " + name + " as cancelled.");
            }
            default -> {
                // Shortlists, tests, interviews, results: linked and shown, but they change nothing yet
                // (the student's own application tracking arrives in Phase 5).
                if (o.linkSource(link(source, SourceLink.Relation.OTHER, now))) {
                    record(o, noticeType(followUp.kind()), null, null, source, now);
                }
                return result(FollowUp.Outcome.APPLIED, o, company, "Update linked", "Linked this "
                        + describe(followUp.kind()).replaceFirst("^an? ", "") + " to " + name + ".");
            }
        }
    }

    private void record(Opportunity o, OpportunityEvent.Type type, String oldValue, String newValue,
            OpportunityDraft.Source source, Instant now) {
        history.save(new OpportunityEvent(o.getId(), type, oldValue, newValue, source.emailId(), source.emailPublicId(),
                source.subject(), now));
    }

    private static FollowUp.Result result(FollowUp.Outcome outcome, Opportunity o, CompanyView company, String change,
            String message) {
        return new FollowUp.Result(outcome, new OpportunityRef(o.getPublicId(), company.name(), o.getTitle(), false, change),
                message);
    }

    private static OpportunityEvent.Type noticeType(FollowUp.Kind kind) {
        return switch (kind) {
            case SHORTLIST -> OpportunityEvent.Type.SHORTLIST_NOTICE;
            case ONLINE_ASSESSMENT -> OpportunityEvent.Type.ASSESSMENT_NOTICE;
            case INTERVIEW_SCHEDULE -> OpportunityEvent.Type.INTERVIEW_NOTICE;
            case RESULT -> OpportunityEvent.Type.RESULT_NOTICE;
            default -> throw new IllegalArgumentException("not a notice: " + kind);
        };
    }

    private static String describe(FollowUp.Kind kind) {
        return switch (kind) {
            case DEADLINE_CHANGE -> "a deadline change";
            case CANCELLATION -> "a cancellation";
            case SHORTLIST -> "a shortlist";
            case ONLINE_ASSESSMENT -> "an online assessment notice";
            case INTERVIEW_SCHEDULE -> "an interview schedule";
            case RESULT -> "a result announcement";
        };
    }

    private static String formatDeadline(Instant at, boolean timeStated) {
        return timeStated ? DATE_TIME.format(at).replace("AM", "am").replace("PM", "pm") + " IST" : DATE.format(at);
    }

    /** @throws Errors.NotFound also for another student's opportunity */
    @Transactional(readOnly = true)
    public List<HistoryItem> history(Long userId, String publicId) {
        Opportunity o = repository.findByUserIdAndPublicId(userId, publicId)
                .orElseThrow(() -> new Errors.NotFound("No such opportunity."));
        return historyOf(o);
    }

    private List<HistoryItem> historyOf(Opportunity o) {
        return history.findByOpportunityIdOrderByCreatedAtAscIdAsc(o.getId()).stream()
                .map(e -> new HistoryItem(e.getType().name(), e.getOldValue(), e.getNewValue(), e.getEmailPublicId(),
                        e.getEmailSubject(), e.getCreatedAt()))
                .toList();
    }

    // ---------------------------------------------------------------- reads for the API
    @Transactional(readOnly = true)
    public List<Summary> list(Long userId) {
        List<Opportunity> opportunities = repository.findByUserId(userId);
        Map<Long, CompanyView> companies = companyService.findByIds(
                opportunities.stream().map(Opportunity::getCompanyId).collect(Collectors.toSet()));
        return opportunities.stream()
                .sorted(LIST_ORDER)
                .map(o -> new Summary(o.getPublicId(), companyRef(companies.get(o.getCompanyId())), o.getTitle(),
                        o.getEmploymentType(), money(o.getCtcPaise()), money(o.getStipendMonthlyPaise()),
                        o.getRegistrationDeadline(), o.isDeadlineTimeStated(), o.getStatus(), o.isDemo(), o.getCreatedAt()))
                .toList();
    }

    /** @throws Errors.NotFound also for another student's opportunity (no existence leak) */
    @Transactional(readOnly = true)
    public Detail detail(Long userId, String publicId) {
        Opportunity o = repository.findByUserIdAndPublicId(userId, publicId)
                .orElseThrow(() -> new Errors.NotFound("No such opportunity."));
        CompanyView company = companyService.findByIds(List.of(o.getCompanyId())).get(o.getCompanyId());
        Map<String, String> branchNames = catalogService.listBranches().stream()
                .collect(Collectors.toMap(BranchResponse::code, BranchResponse::name));
        Map<Long, SkillView> known = knownSkills(o.getSkills());

        Requirements requirements = new Requirements(o.getMinCgpa(), o.getMinClass10Pct(), o.getMinClass12Pct(),
                o.getMaxActiveBacklogs(), o.getMaxHistoricalBacklogs(), o.isAllBranches(),
                o.getEligibleBranches().stream().map(code -> new BranchRef(code, branchNames.getOrDefault(code, code))).toList(),
                List.copyOf(o.getUnmatchedBranches()),
                o.getGradYears().stream().map(Short::intValue).sorted().toList(),
                skillNames(o.getSkills(), RequiredSkill.Requirement.MANDATORY, known),
                skillNames(o.getSkills(), RequiredSkill.Requirement.PREFERRED, known),
                o.getExtraConditions());
        List<Source> sources = o.getSources().stream()
                .sorted(Comparator.comparing(SourceLink::getEmailReceivedAt))
                .map(s -> new Source(s.getEmailPublicId(), s.getEmailSubject(), s.getRelation(), s.getEmailReceivedAt()))
                .toList();
        return new Detail(o.getPublicId(), companyRef(company), o.getTitle(), o.getEmploymentType(), money(o.getCtcPaise()),
                money(o.getStipendMonthlyPaise()), o.getCompensationRaw(), o.getRegistrationDeadline(),
                o.isDeadlineTimeStated(), o.isDeadlineTimezoneStated(), o.getRegistrationUrl(), o.getBondDetails(),
                o.getStatus(), o.isDemo(), requirements, Map.copyOf(o.getEvidence()), unknownFields(o, requirements),
                sources, historyOf(o), overrides.findFieldPaths(o.getId()).stream().sorted().toList(), o.getVersion(),
                o.getCreatedAt());
    }

    /** Opportunities an email created or matched (for the paste result and the email view). */
    @Transactional(readOnly = true)
    public List<OpportunityRef> forEmail(Long userId, Long emailId) {
        List<Opportunity> found = repository.findByUserIdAndSourceEmail(userId, emailId);
        Map<Long, CompanyView> companies = companyService.findByIds(
                found.stream().map(Opportunity::getCompanyId).collect(Collectors.toSet()));
        return found.stream().map(o -> {
            SourceLink.Relation relation = o.getSources().stream().filter(s -> s.getSourceEmailId().equals(emailId))
                    .map(SourceLink::getRelation).findFirst().orElse(SourceLink.Relation.OTHER);
            String change = switch (relation) {
                case UPDATED_DEADLINE -> "Deadline updated";
                case CANCELLED -> "Marked cancelled";
                default -> null;
            };
            return new OpportunityRef(o.getPublicId(), companies.get(o.getCompanyId()).name(), o.getTitle(),
                    relation == SourceLink.Relation.CREATED, change);
        }).toList();
    }

    // ---------------------------------------------------------------- reads for eligibility
    @Transactional(readOnly = true)
    public List<RequirementsView> requirementsForUser(Long userId) {
        List<Opportunity> opportunities = repository.findByUserId(userId);
        Map<Long, SkillView> known = knownSkills(opportunities.stream().flatMap(o -> o.getSkills().stream()).toList());
        return opportunities.stream().map(o -> requirementsView(o, known)).toList();
    }

    @Transactional(readOnly = true)
    public Optional<RequirementsView> requirementsFor(Long userId, Long opportunityId) {
        return repository.findByIdAndUserId(opportunityId, userId).map(o -> requirementsView(o, knownSkills(o.getSkills())));
    }

    @Transactional(readOnly = true)
    public Optional<Long> idOf(Long userId, String publicId) {
        return repository.findByUserIdAndPublicId(userId, publicId).map(Opportunity::getId);
    }

    // ---------------------------------------------------------------- helpers
    /** Open first, soonest deadline first (unknown deadlines last), then newest. */
    private static final Comparator<Opportunity> LIST_ORDER = Comparator
            .comparing((Opportunity o) -> o.getStatus() != OpportunityStatus.OPEN)
            .thenComparing(Opportunity::getRegistrationDeadline, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Opportunity::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()));

    private RequirementsView requirementsView(Opportunity o, Map<Long, SkillView> known) {
        List<SkillNeed> mandatory = o.getSkills().stream()
                .filter(s -> s.getRequirement() == RequiredSkill.Requirement.MANDATORY)
                .map(s -> s.getSkillId() != null && known.containsKey(s.getSkillId())
                        ? new SkillNeed(known.get(s.getSkillId()).name(), true)
                        : new SkillNeed(s.getRawName(), false))
                .toList();
        return new RequirementsView(o.getId(), o.getPublicId(), o.getMinCgpa(), o.getMinClass10Pct(), o.getMinClass12Pct(),
                o.getMaxActiveBacklogs(), o.getMaxHistoricalBacklogs(), o.isAllBranches(), Set.copyOf(o.getEligibleBranches()),
                List.copyOf(o.getUnmatchedBranches()),
                o.getGradYears().stream().map(Short::intValue).collect(Collectors.toUnmodifiableSet()),
                mandatory, o.getExtraConditions());
    }

    /** Builds the skill list (dictionary-resolved where possible); also used by corrections. */
    List<RequiredSkill> buildSkills(List<String> mandatory, List<String> preferred) {
        Map<String, RequiredSkill.Requirement> wanted = new LinkedHashMap<>();
        Map<String, String> rawByKey = new HashMap<>();
        for (String name : Objects.requireNonNullElse(mandatory, List.<String>of())) {
            String key = name.strip().toLowerCase(Locale.ROOT);
            rawByKey.putIfAbsent(key, name.strip());
            wanted.put(key, RequiredSkill.Requirement.MANDATORY);
        }
        for (String name : Objects.requireNonNullElse(preferred, List.<String>of())) {
            String key = name.strip().toLowerCase(Locale.ROOT);
            rawByKey.putIfAbsent(key, name.strip());
            wanted.putIfAbsent(key, RequiredSkill.Requirement.PREFERRED); // mandatory wins
        }
        Map<String, SkillView> resolved = catalogService.resolveSkills(rawByKey.values());
        List<RequiredSkill> result = new ArrayList<>();
        Set<Long> seenSkills = new LinkedHashSet<>();
        wanted.forEach((key, requirement) -> {
            String raw = rawByKey.get(key);
            SkillView skill = resolved.get(SkillNames.normalize(raw));
            if (skill != null && !seenSkills.add(skill.id())) {
                return; // "JS" and "JavaScript" in the same email: keep the first
            }
            result.add(new RequiredSkill(skill == null ? null : skill.id(), raw.length() <= 80 ? raw : raw.substring(0, 80),
                    requirement));
        });
        return result;
    }

    private Map<Long, SkillView> knownSkills(Collection<RequiredSkill> skills) {
        return catalogService.findSkillsByIds(skills.stream().map(RequiredSkill::getSkillId).filter(Objects::nonNull)
                .collect(Collectors.toSet()));
    }

    private static List<String> skillNames(List<RequiredSkill> skills, RequiredSkill.Requirement requirement,
            Map<Long, SkillView> known) {
        return skills.stream().filter(s -> s.getRequirement() == requirement)
                .map(s -> s.getSkillId() != null && known.containsKey(s.getSkillId())
                        ? known.get(s.getSkillId()).name() : s.getRawName())
                .toList();
    }

    private static Map<String, String> evidence(Map<String, String> evidence) {
        Map<String, String> clean = new LinkedHashMap<>();
        if (evidence != null) {
            evidence.forEach((field, quote) -> {
                if (field != null && field.length() <= MAX_EVIDENCE_FIELD && quote != null && !quote.isBlank()) {
                    clean.put(field, quote.length() <= MAX_QUOTE ? quote : quote.substring(0, MAX_QUOTE));
                }
            });
        }
        return clean;
    }

    private static List<String> unknownFields(Opportunity o, Requirements r) {
        List<String> unknown = new ArrayList<>();
        if (o.getTitle() == null) {
            unknown.add("title");
        }
        if (o.getEmploymentType() == null) {
            unknown.add("employmentType");
        }
        if (o.getCtcPaise() == null && o.getStipendMonthlyPaise() == null) {
            unknown.add("compensation");
        }
        if (o.getRegistrationDeadline() == null) {
            unknown.add("registrationDeadline");
        }
        if (o.getRegistrationUrl() == null) {
            unknown.add("registrationUrl");
        }
        if (r.minCgpa() == null) {
            unknown.add("minCgpa");
        }
        if (r.minClass10Pct() == null) {
            unknown.add("minClass10Pct");
        }
        if (r.minClass12Pct() == null) {
            unknown.add("minClass12Pct");
        }
        if (!r.allBranches() && r.eligibleBranches().isEmpty() && r.unmatchedBranches().isEmpty()) {
            unknown.add("eligibleBranches");
        }
        if (r.gradYears().isEmpty()) {
            unknown.add("gradYears");
        }
        if (r.maxActiveBacklogs() == null) {
            unknown.add("maxActiveBacklogs");
        }
        if (r.maxHistoricalBacklogs() == null) {
            unknown.add("maxHistoricalBacklogs");
        }
        return unknown;
    }

    private static SourceLink link(OpportunityDraft.Source source, SourceLink.Relation relation, Instant now) {
        return new SourceLink(source.emailId(), source.emailPublicId(), source.subject(), source.receivedAt(), relation, now);
    }

    private static CompanyRef companyRef(CompanyView company) {
        return company == null ? null : new CompanyRef(company.publicId(), company.name(), company.demo());
    }

    private static Money money(Long paise) {
        return paise == null ? null : Money.inr(paise);
    }

    /** "Software Engineer - I" and "software engineer I" are the same role for duplicate checks. */
    static String normalizeRole(String title) {
        if (title == null) {
            return "";
        }
        String n = title.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
        return n.length() <= 200 ? n : n.substring(0, 200);
    }
}
