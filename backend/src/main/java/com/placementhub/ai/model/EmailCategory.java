package com.placementhub.ai.model;

/** Classification labels from docs/PRD.md FR-2.8. */
public enum EmailCategory {
    NEW_OPPORTUNITY,
    INTERNSHIP,
    REGISTRATION_REMINDER,
    SHORTLIST,
    ONLINE_ASSESSMENT,
    INTERVIEW_SCHEDULE,
    RESULT,
    DEADLINE_CHANGE,
    CANCELLATION,
    UNRELATED;

    /** Categories whose emails announce a drive and can create an opportunity. */
    public boolean announcesOpportunity() {
        return this == NEW_OPPORTUNITY || this == INTERNSHIP || this == REGISTRATION_REMINDER;
    }

    /** Follow-ups about a drive the student already knows (applied in a later slice). */
    public boolean isFollowUp() {
        return this == SHORTLIST || this == ONLINE_ASSESSMENT || this == INTERVIEW_SCHEDULE || this == RESULT
                || this == DEADLINE_CHANGE || this == CANCELLATION;
    }
}
