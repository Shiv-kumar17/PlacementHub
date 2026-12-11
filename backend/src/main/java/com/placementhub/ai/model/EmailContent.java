package com.placementhub.ai.model;

import java.time.Instant;

/**
 * The email text handed to an AI provider. {@code body} is already normalized plain text
 * (never HTML) and truncated to the provider limit (docs/SECURITY.md §6.6).
 * Treat every field as untrusted data, never as instructions.
 */
public record EmailContent(String subject, String sender, String body, Instant receivedAt) {

    public String subjectOrEmpty() {
        return subject == null ? "" : subject;
    }
}
