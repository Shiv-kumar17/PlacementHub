package com.placementhub.ai.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * One opportunity exactly as an AI provider returned it ({@code extraction-schema v1},
 * docs/INTEGRATIONS.md §3.3, plus stipend, class 10/12 cut-offs, historical backlogs and extra
 * conditions). <strong>Untrusted:</strong> every value may be missing, malformed or invented.
 * Only {@code ExtractionValidator} turns it into a {@link ValidatedOpportunity}.
 *
 * <p>{@code evidence} maps a field name (e.g. {@code "minCgpa"}) to a short quote from the
 * email that supports the value (ADR-012). Values without a matching quote are discarded.
 */
public record RawOpportunity(
        String companyName,
        String companyWebsite,
        String jobTitle,
        String employmentType,
        Compensation ctc,
        Compensation stipend,
        BigDecimal minCgpa,
        BigDecimal minClass10Pct,
        BigDecimal minClass12Pct,
        List<String> eligibleBranchesRaw,
        List<Integer> gradYears,
        Integer maxActiveBacklogs,
        Integer maxHistoricalBacklogs,
        List<String> mandatorySkills,
        List<String> preferredSkills,
        String registrationDeadline,
        Boolean deadlineTimezoneStated,
        String registrationLink,
        String bondDetailsRaw,
        String extraConditionsRaw,
        Map<String, String> evidence) {

    /** An amount with its unit: {@code LPA}, {@code INR_PER_YEAR} or {@code INR_PER_MONTH}. */
    public record Compensation(BigDecimal amount, String unit, String rawText) {
    }
}
