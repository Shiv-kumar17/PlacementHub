package com.placementhub.ai.model;

import java.util.Map;

/**
 * What a provider read from a follow-up email (today: the new deadline in a "deadline
 * extended" email). <strong>Untrusted</strong>, like {@link RawOpportunity}: validated by
 * {@code ExtractionValidator.validateFollowUp} before use.
 *
 * <p>Which opportunity the follow-up is about is <em>not</em> decided here: the opportunity
 * module matches it deterministically against the student's own list.
 */
public record RawFollowUp(String newDeadline, Boolean deadlineTimezoneStated, Map<String, String> evidence) {
}
