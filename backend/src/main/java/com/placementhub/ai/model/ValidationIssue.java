package com.placementhub.ai.model;

/**
 * Something the validator rejected or noted. Stored on the extraction run and shown to the
 * student, so they know which values were dropped and why.
 *
 * @param opportunityIndex which opportunity in the email (0-based); -1 for the whole email
 * @param code             e.g. {@code UNSUPPORTED_BY_SOURCE}, {@code OUT_OF_RANGE}, {@code INVALID_FORMAT}
 */
public record ValidationIssue(int opportunityIndex, String field, String code, String message) {

    public static final String UNSUPPORTED_BY_SOURCE = "UNSUPPORTED_BY_SOURCE";
    public static final String OUT_OF_RANGE = "OUT_OF_RANGE";
    public static final String INVALID_FORMAT = "INVALID_FORMAT";
    public static final String MISSING_UNIT = "MISSING_UNIT";
    public static final String ASSUMED = "ASSUMED";
    public static final String MISSING_COMPANY = "MISSING_COMPANY";
}
