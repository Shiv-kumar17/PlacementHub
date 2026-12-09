package com.placementhub.common.logging;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LogRedactorTest {

    @Test
    void masksEmailAddressesButKeepsDomain() {
        assertThat(LogRedactor.redact("Login failed for asha.sharma@example.edu (attempt 3)"))
                .isEqualTo("Login failed for a***@example.edu (attempt 3)");
    }

    @Test
    void masksAuthorizationHeadersAndBearerTokens() {
        assertThat(LogRedactor.redact("Authorization: Bearer abc.def.ghi"))
                .isEqualTo("Authorization: [REDACTED]");
        assertThat(LogRedactor.redact("calling gmail with bearer ya29.a0AfH6SMB"))
                .isEqualTo("calling gmail with bearer [REDACTED]");
    }

    @Test
    void masksSecretKeyValuePairsInTextAndJson() {
        assertThat(LogRedactor.redact("password=hunter2hunter2&next=/app"))
                .isEqualTo("password=[REDACTED]&next=/app");
        assertThat(LogRedactor.redact("{\"refresh_token\":\"1//0gAbc\",\"scope\":\"gmail.readonly\"}"))
                .isEqualTo("{\"refresh_token\":\"[REDACTED]\",\"scope\":\"gmail.readonly\"}");
        assertThat(LogRedactor.redact("GEMINI api_key: AIzaSyD-x")).isEqualTo("GEMINI api_key: [REDACTED]");
    }

    @Test
    void masksJwtsAndLongTokenLikeStrings() {
        String jwt = "eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiIxMjMifQ.c2lnbmF0dXJl";
        assertThat(LogRedactor.redact("id token " + jwt + " received")).isEqualTo("id token [REDACTED] received");
        assertThat(LogRedactor.redact("key dGhpcyBpcyBhIGxvbmcgc2VjcmV0IGtleSBmb3IgdGVzdHM= loaded"))
                .isEqualTo("key [REDACTED] loaded");
        String path = "GET /api/v1/me/career-weights/and-a-much-longer-lowercase-path";
        assertThat(LogRedactor.redact(path)).isEqualTo(path);
    }

    @Test
    void keepsIdentifiersNeededToCorrelateLogs() {
        String text = "user 01JEXAMPLE0000000000000000 request 3f2b8c1e-9a4d-4c7e-8f00-123456789abc saved 3 skills";
        assertThat(LogRedactor.redact(text)).isEqualTo(text);
        assertThat(LogRedactor.redact(null)).isNull();
        assertThat(LogRedactor.redact("")).isEmpty();
    }

    @Test
    void jsonFormatterRedactsMessageMdcAndStackTrace() {
        LoggerContext context = new LoggerContext();
        LoggingEvent event = new LoggingEvent("x", context.getLogger("com.placementhub.Test"), Level.WARN,
                "Duplicate account {}", new IllegalStateException("key 'ravi@example.edu' exists"),
                new Object[] {"ravi@example.edu"});
        event.setMDCPropertyMap(Map.of("requestId", "req-1", "note", "token=abc"));

        String line = new RedactingJsonLogFormatter().format(event);

        assertThat(line).doesNotContain("ravi@example.edu").doesNotContain("token=abc");
        assertThat(line).contains("\"message\":\"Duplicate account r***@example.edu\"");
        assertThat(line).contains("\"requestId\":\"req-1\"").contains("\"level\":\"WARN\"");
        assertThat(line).contains("IllegalStateException: key 'r***@example.edu' exists");
        assertThat(line).endsWith("\n");
    }
}
