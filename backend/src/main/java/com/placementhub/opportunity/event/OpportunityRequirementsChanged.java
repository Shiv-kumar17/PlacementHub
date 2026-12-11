package com.placementhub.opportunity.event;

/**
 * Published when an opportunity is created or its requirements change. The eligibility
 * module listens and recomputes; the opportunity module does not know eligibility exists
 * (docs/ARCHITECTURE.md §1, rule 2).
 */
public record OpportunityRequirementsChanged(Long userId, Long opportunityId) {
}
