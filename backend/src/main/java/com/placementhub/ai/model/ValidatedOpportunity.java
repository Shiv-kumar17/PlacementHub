package com.placementhub.ai.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * An opportunity after deterministic validation: types checked, ranges checked, every value
 * backed by a quote that really appears in the email. Any field may be {@code null}, meaning
 * "the email does not say" (or what it said failed validation). Nothing here was guessed.
 *
 * @param evidence quote per accepted field, for the "why do we think this?" view
 */
public record ValidatedOpportunity(
        String companyName,
        String companyWebsite,
        String jobTitle,
        EmploymentType employmentType,
        Long ctcPaise,
        Long stipendMonthlyPaise,
        String compensationRaw,
        BigDecimal minCgpa,
        BigDecimal minClass10Pct,
        BigDecimal minClass12Pct,
        List<String> eligibleBranchesRaw,
        List<Integer> gradYears,
        Integer maxActiveBacklogs,
        Integer maxHistoricalBacklogs,
        List<String> mandatorySkills,
        List<String> preferredSkills,
        Instant registrationDeadline,
        boolean deadlineTimeStated,
        boolean deadlineTimezoneStated,
        String registrationUrl,
        String bondDetails,
        String extraConditions,
        Map<String, String> evidence) {
}
