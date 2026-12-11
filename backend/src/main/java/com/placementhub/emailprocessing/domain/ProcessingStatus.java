package com.placementhub.emailprocessing.domain;

public enum ProcessingStatus {
    /** Not a placement email; only metadata matters. */
    SKIPPED,
    PENDING_EXTRACTION,
    /** At least one opportunity was created or matched. */
    EXTRACTED,
    /** The reader failed (e.g. provider error); can be retried. */
    FAILED,
    /** Placement-related but nothing could be created automatically (e.g. a follow-up, or no company name). */
    NEEDS_REVIEW
}
