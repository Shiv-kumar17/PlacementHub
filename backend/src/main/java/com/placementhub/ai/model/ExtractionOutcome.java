package com.placementhub.ai.model;

import java.util.List;

/**
 * Result of running classification + extraction + validation over one email.
 *
 * @param failed true if the provider itself failed (network, bad JSON); the email can be retried
 */
public record ExtractionOutcome(EmailCategory category, List<ValidatedOpportunity> opportunities,
        /** Set for deadline-change emails; {@code null} otherwise. */
        ValidatedFollowUp followUp,
        List<ValidationIssue> issues, boolean failed) {

    public static ExtractionOutcome failure() {
        return new ExtractionOutcome(null, List.of(), null, List.of(), true);
    }
}
