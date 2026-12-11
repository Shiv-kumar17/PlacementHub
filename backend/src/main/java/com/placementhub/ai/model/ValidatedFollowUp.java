package com.placementhub.ai.model;

import java.time.Instant;
import java.util.Map;

/**
 * A validated follow-up. {@code newDeadline} is {@code null} when the email gave no readable
 * new date (or the date failed validation); then nothing is changed automatically.
 */
public record ValidatedFollowUp(Instant newDeadline, boolean deadlineTimeStated, boolean deadlineTimezoneStated,
        Map<String, String> evidence) {
}
