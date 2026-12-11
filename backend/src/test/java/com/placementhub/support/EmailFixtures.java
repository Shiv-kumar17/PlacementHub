package com.placementhub.support;

import com.placementhub.ai.model.EmailContent;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

/**
 * Loads the synthetic emails in {@code src/test/resources/emails}. Format: a "Subject:" line,
 * a "From:" line, a blank line, then the body. All companies in them are fictional.
 */
public final class EmailFixtures {

    /** Fixed "received" time so date logic (e.g. a deadline without a year) is deterministic. */
    public static final Instant RECEIVED = Instant.parse("2026-12-09T10:00:00Z");

    private EmailFixtures() {
    }

    public record Fixture(String subject, String sender, String body) {
        public EmailContent content() {
            return new EmailContent(subject, sender, body, RECEIVED);
        }
    }

    public static Fixture load(String name) {
        try (InputStream in = EmailFixtures.class.getResourceAsStream("/emails/" + name)) {
            if (in == null) {
                throw new IllegalArgumentException("no fixture " + name);
            }
            List<String> lines = new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n").lines().toList();
            String subject = lines.get(0).replaceFirst("^Subject:\\s*", "");
            String sender = lines.get(1).replaceFirst("^From:\\s*", "");
            String body = String.join("\n", lines.subList(3, lines.size()));
            return new Fixture(subject, sender, body);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
