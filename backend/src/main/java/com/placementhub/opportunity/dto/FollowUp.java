package com.placementhub.opportunity.dto;

import com.placementhub.opportunity.dto.OpportunityDtos.OpportunityRef;
import java.time.Instant;

/**
 * A follow-up email to apply to one of the student's opportunities. Built by the
 * email-processing module, so this module doesn't depend on the AI module.
 *
 * @param text        subject + body, used to find which of the student's companies (and role) it names
 * @param newDeadline for {@link Kind#DEADLINE_CHANGE}: the validated new date, or {@code null} if unreadable
 */
public record FollowUp(Kind kind, String text, Instant newDeadline, boolean deadlineTimeStated,
        boolean deadlineTimezoneStated) {

    public enum Kind { DEADLINE_CHANGE, CANCELLATION, SHORTLIST, ONLINE_ASSESSMENT, INTERVIEW_SCHEDULE, RESULT }

    /**
     * {@code APPLIED}: changed (or, for notices, linked). {@code ALREADY}: nothing new to change.
     * {@code NO_MATCH} / {@code AMBIGUOUS} / {@code MISSING_DATE}: nothing changed; the student reviews it.
     */
    public enum Outcome { APPLIED, ALREADY, KEPT_CORRECTION, NO_MATCH, AMBIGUOUS, MISSING_DATE }

    public record Result(Outcome outcome, OpportunityRef opportunity, String message) {

        /** Matched and dealt with (including "kept the student's correction"); no review needed. */
        public boolean handled() {
            return outcome == Outcome.APPLIED || outcome == Outcome.ALREADY || outcome == Outcome.KEPT_CORRECTION;
        }
    }
}
