package com.placementhub.common.error;

import java.util.List;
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

    /** One invalid field, reported in the {@code errors} array of a validation problem. */
    public record FieldIssue(String field, String message) {
    }

    /** 400 for rule violations that Bean Validation cannot express (e.g. password policy). */
    public static final class InvalidInput extends ApiException {
        private final List<FieldIssue> issues;

        public InvalidInput(String field, String detail) {
            this(List.of(new FieldIssue(field, detail)));
        }

        public InvalidInput(List<FieldIssue> issues) {
            super(HttpStatus.BAD_REQUEST, "validation", "Validation failed",
                    issues.size() == 1 ? issues.get(0).message() : "One or more fields are invalid.");
            if (issues.isEmpty()) {
                throw new IllegalArgumentException("issues must not be empty");
            }
            this.issues = List.copyOf(issues);
        }

        public List<FieldIssue> getIssues() {
            return issues;
        }
    }

    /** 422: the request is well-formed but breaks a business rule (e.g. all weights zero). */
    public static final class BusinessRuleViolation extends ApiException {
        public BusinessRuleViolation(String detail) {
            super(HttpStatus.UNPROCESSABLE_CONTENT, "business-rule", "Business rule violated", detail);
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
