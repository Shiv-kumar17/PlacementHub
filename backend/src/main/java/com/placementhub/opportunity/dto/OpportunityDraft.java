package com.placementhub.opportunity.dto;

import com.placementhub.opportunity.domain.EmploymentType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Validated facts about one opportunity, ready to store. Built by the email-processing module
 * from the AI module's validated output, so this module depends on neither of them.
 */
public record OpportunityDraft(
        String companyName,
        String companyWebsite,
        String title,
        EmploymentType employmentType,
        Long ctcPaise,
        Long stipendMonthlyPaise,
        String compensationRaw,
        BigDecimal minCgpa,
        BigDecimal minClass10Pct,
        BigDecimal minClass12Pct,
        Integer maxActiveBacklogs,
        Integer maxHistoricalBacklogs,
        List<String> eligibleBranchesRaw,
        List<Integer> gradYears,
        List<String> mandatorySkills,
        List<String> preferredSkills,
        Instant registrationDeadline,
        boolean deadlineTimeStated,
        boolean deadlineTimezoneStated,
        String registrationUrl,
        String bondDetails,
        String extraConditions,
        Map<String, String> evidence) {

    /** The email the facts came from. */
    public record Source(Long emailId, String emailPublicId, String subject, Instant receivedAt) {
    }
}
