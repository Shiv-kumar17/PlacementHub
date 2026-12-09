package com.placementhub.common.error;

import org.springframework.http.HttpStatus;

/**
 * Base type for expected, client-facing errors. The message is safe to show to users;
 * never put internal details (SQL, stack traces, upstream bodies) in it.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String problemType;
    private final String title;

    protected ApiException(HttpStatus status, String problemType, String title, String detail) {
        super(detail);
        this.status = status;
        this.problemType = problemType;
        this.title = title;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getProblemType() {
        return problemType;
    }

    public String getTitle() {
        return title;
    }
}
