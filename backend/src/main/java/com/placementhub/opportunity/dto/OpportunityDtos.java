package com.placementhub.opportunity.dto;

import com.placementhub.common.money.Money;
import com.placementhub.opportunity.domain.EmploymentType;
import com.placementhub.opportunity.domain.OpportunityStatus;
import com.placementhub.opportunity.domain.SourceLink;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** API and cross-module views of opportunities. Entities never leave the module. */
public final class OpportunityDtos {

    private OpportunityDtos() {
    }

    public record CompanyRef(String id, String name, boolean demo) {
    }

    /**
     * What an email produced: a new opportunity, or a match with one the student already has.
     *
     * @param change what a follow-up did to it ("Deadline updated", "Marked cancelled"...), else {@code null}
     */
    public record OpportunityRef(String id, String companyName, String title, boolean created, String change) {
    }

    /** One history entry. Deadlines are ISO-8601 UTC strings in old/new value. */
    public record HistoryItem(String type, String oldValue, String newValue, String emailId, String emailSubject,
            Instant at) {
    }

    public record Summary(
            String id,
            CompanyRef company,
            String title,
            EmploymentType employmentType,
            Money ctc,
            Money stipendMonthly,
            Instant registrationDeadline,
            boolean deadlineTimeStated,
            OpportunityStatus status,
            boolean demo,
            Instant createdAt) {
    }

    public record BranchRef(String code, String name) {
    }

    public record Requirements(
            BigDecimal minCgpa,
            BigDecimal minClass10Pct,
            BigDecimal minClass12Pct,
            Integer maxActiveBacklogs,
            Integer maxHistoricalBacklogs,
            boolean allBranches,
            List<BranchRef> eligibleBranches,
            List<String> unmatchedBranches,
            List<Integer> gradYears,
            List<String> mandatorySkills,
            List<String> preferredSkills,
            String extraConditions) {
    }

    public record Source(String emailId, String subject, SourceLink.Relation relation, Instant receivedAt) {
    }

    public record Detail(
            String id,
            CompanyRef company,
            String title,
            EmploymentType employmentType,
            Money ctc,
            Money stipendMonthly,
            String compensationRaw,
            Instant registrationDeadline,
            boolean deadlineTimeStated,
            boolean deadlineTimezoneStated,
            String registrationUrl,
            String bondDetails,
            OpportunityStatus status,
            boolean demo,
            Requirements requirements,
            /** Field name → the quote from the email it was read from. */
            Map<String, String> evidence,
            /** Fields the email did not state (shown as "not mentioned", never as 0). */
            List<String> unknownFields,
            List<Source> sources,
            /** Changes from follow-up emails, oldest first. */
            List<HistoryItem> history,
            /** Fields the student corrected (FR-3.5); later emails never overwrite them. */
            List<String> overriddenFields,
            /** Send back with PATCH; a stale version gets 409. */
            Integer version,
            Instant createdAt) {
    }

    /** A mandatory skill as the eligibility engine sees it. */
    public record SkillNeed(String name, boolean inDictionary) {
    }

    /** Everything eligibility needs about one opportunity's requirements. */
    public record RequirementsView(
            Long opportunityId,
            String publicId,
            BigDecimal minCgpa,
            BigDecimal minClass10Pct,
            BigDecimal minClass12Pct,
            Integer maxActiveBacklogs,
            Integer maxHistoricalBacklogs,
            boolean allBranches,
            Set<String> branchCodes,
            List<String> unmatchedBranches,
            Set<Integer> gradYears,
            List<SkillNeed> mandatorySkills,
            String extraConditions) {
    }
}
