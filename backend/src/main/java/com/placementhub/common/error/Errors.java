package com.placementhub.common.error;

import org.springframework.http.HttpStatus;

/** Concrete {@link ApiException} types shared by all modules. */
public final class Errors {

    private Errors() {
    }

    /** 404. Also used for resources that exist but belong to another user (no existence leak). */
    public static final class NotFound extends ApiException {
        public NotFound(String detail) {
            super(HttpStatus.NOT_FOUND, "not-found", "Resource not found", detail);
        }
    }

    public static final class Conflict extends ApiException {
        public Conflict(String detail) {
            super(HttpStatus.CONFLICT, "conflict", "Conflict", detail);
        }
    }

    /** 400 for rule violations that Bean Validation cannot express (e.g. password policy). */
    public static final class InvalidInput extends ApiException {
        private final String field;

        public InvalidInput(String field, String detail) {
            super(HttpStatus.BAD_REQUEST, "validation", "Validation failed", detail);
            this.field = field;
        }

        public String getField() {
            return field;
        }
    }

    public static final class Unauthorized extends ApiException {
        public Unauthorized(String detail) {
            super(HttpStatus.UNAUTHORIZED, "unauthorized", "Authentication required", detail);
        }
    }

    public static final class TooManyRequests extends ApiException {
        private final long retryAfterSeconds;

        public TooManyRequests(long retryAfterSeconds) {
            super(HttpStatus.TOO_MANY_REQUESTS, "rate-limited", "Too many requests",
                    "Too many requests. Please try again later.");
            this.retryAfterSeconds = retryAfterSeconds;
        }

        public long getRetryAfterSeconds() {
            return retryAfterSeconds;
        }
    }
}
