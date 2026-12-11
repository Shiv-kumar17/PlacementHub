package com.placementhub.ai.service;

import com.placementhub.ai.config.AiProperties;
import com.placementhub.ai.domain.ExtractionRun;
import com.placementhub.ai.integration.AiProvider;
import com.placementhub.ai.model.EmailCategory;
import com.placementhub.ai.model.EmailContent;
import com.placementhub.ai.model.ExtractionOutcome;
import com.placementhub.ai.model.RawFollowUp;
import com.placementhub.ai.model.RawOpportunity;
import com.placementhub.ai.model.ValidatedFollowUp;
import java.util.LinkedHashMap;
import java.util.Map;
import com.placementhub.ai.model.ValidatedOpportunity;
import com.placementhub.ai.model.ValidationIssue;
import com.placementhub.ai.repository.ExtractionRunRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * The AI module's entry point (facade): classify → extract → validate, and record the run.
 * Callers get only validated data; the raw provider output never leaves this module except
 * as the audit JSON on {@link ExtractionRun}.
 */
@Service
public class ExtractionService {

    private static final Logger log = LoggerFactory.getLogger(ExtractionService.class);

    private final AiProvider provider;
    private final ExtractionValidator validator;
    private final ExtractionRunRepository runs;
    private final JsonMapper json;
    private final AiProperties properties;

    public ExtractionService(AiProvider provider, ExtractionValidator validator, ExtractionRunRepository runs,
            JsonMapper json, AiProperties properties) {
        this.provider = provider;
        this.validator = validator;
        this.runs = runs;
        this.json = json;
        this.properties = properties;
    }

    @Transactional
    public ExtractionOutcome run(Long sourceEmailId, EmailContent content) {
        EmailContent bounded = truncate(content);
        String sourceText = bounded.subjectOrEmpty() + "\n" + bounded.body();
        long started = System.nanoTime();
        EmailCategory category;
        List<RawOpportunity> raw = List.of();
        RawFollowUp rawFollowUp = null;
        try {
            category = provider.classify(bounded);
            if (category.announcesOpportunity()) {
                raw = provider.extract(bounded);
            } else if (category == EmailCategory.DEADLINE_CHANGE) {
                rawFollowUp = provider.extractFollowUp(bounded);
            }
        } catch (RuntimeException e) {
            // Never log the email content or the provider's message (it may echo the content).
            log.warn("AI provider {} failed on email id {}: {}", provider.name(), sourceEmailId, e.getClass().getSimpleName());
            runs.save(ExtractionRun.failed(sourceEmailId, provider.name(), provider.model(), provider.promptVersion(),
                    elapsedMs(started)));
            return ExtractionOutcome.failure();
        }

        List<ValidatedOpportunity> validated = new ArrayList<>();
        List<ValidationIssue> issues = new ArrayList<>();
        int limit = Math.min(raw.size(), properties.maxOpportunitiesPerEmail());
        if (raw.size() > limit) {
            issues.add(new ValidationIssue(-1, "opportunities", ValidationIssue.OUT_OF_RANGE,
                    "Only the first " + limit + " opportunities in this email were read."));
        }
        for (int i = 0; i < limit; i++) {
            ExtractionValidator.Result result = validator.validate(i, raw.get(i), sourceText, bounded.receivedAt());
            issues.addAll(result.issues());
            if (result.opportunity().companyName() != null) {
                validated.add(result.opportunity());
            }
        }

        ValidatedFollowUp followUp = null;
        if (rawFollowUp != null) {
            ExtractionValidator.FollowUpResult result = validator.validateFollowUp(rawFollowUp, sourceText, bounded.receivedAt());
            followUp = result.followUp();
            issues.addAll(result.issues());
        }

        Map<String, Object> rawOutput = new LinkedHashMap<>();
        rawOutput.put("opportunities", raw.subList(0, limit));
        rawOutput.put("followUp", rawFollowUp);
        runs.save(ExtractionRun.success(sourceEmailId, provider.name(), provider.model(), provider.promptVersion(),
                category.name(), elapsedMs(started), json.writeValueAsString(rawOutput), json.writeValueAsString(issues)));
        log.info("Extracted email id {} with {}: category={}, opportunities={}, issues={}", sourceEmailId,
                provider.name(), category, validated.size(), issues.size());
        return new ExtractionOutcome(category, List.copyOf(validated), followUp, List.copyOf(issues), false);
    }

    /** Issues from the latest run over an email, for the email detail view. */
    @Transactional(readOnly = true)
    public Optional<RunSummary> latestRun(Long sourceEmailId) {
        return runs.findFirstBySourceEmailIdOrderByIdDesc(sourceEmailId).map(run -> new RunSummary(
                run.getProvider(), run.getPromptVersion(), run.getStatus(), run.getCreatedAt(),
                run.getValidationIssues() == null ? List.of()
                        : json.readValue(run.getValidationIssues(), new TypeReference<List<ValidationIssue>>() { })));
    }

    public record RunSummary(String provider, String rulesVersion, String status, java.time.Instant ranAt,
            List<ValidationIssue> issues) {
    }

    public String providerName() {
        return provider.name();
    }

    private EmailContent truncate(EmailContent content) {
        String body = content.body() == null ? "" : content.body();
        if (body.length() <= properties.maxBodyChars()) {
            return content;
        }
        return new EmailContent(content.subject(), content.sender(), body.substring(0, properties.maxBodyChars()),
                content.receivedAt());
    }

    private static int elapsedMs(long startedNanos) {
        return (int) Math.min(Integer.MAX_VALUE, (System.nanoTime() - startedNanos) / 1_000_000);
    }
}
