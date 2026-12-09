package com.placementhub.common.logging;

import ch.qos.logback.classic.pattern.ThrowableProxyConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.boot.json.JsonWriter;
import org.springframework.boot.logging.structured.StructuredLogFormatter;

/**
 * One JSON object per log line, for production (any profile except {@code dev}). Every
 * free-text field (message, MDC values, stack trace) passes through {@link LogRedactor}.
 *
 * <p>Enabled in {@code logback-spring.xml} via Spring Boot's {@code StructuredLogEncoder}.
 * Example line:
 * <pre>{"time":"2026-12-09T18:00:00Z","level":"WARN","logger":"c.p.auth.AuthService",
 * "thread":"http-nio-8080-exec-1","message":"Login failed for a***@example.edu",
 * "mdc":{"requestId":"…","userId":"42"}}</pre>
 */
public class RedactingJsonLogFormatter implements StructuredLogFormatter<ILoggingEvent> {

    private final ThrowableProxyConverter throwableConverter = new ThrowableProxyConverter();

    private final JsonWriter<ILoggingEvent> writer = JsonWriter.<ILoggingEvent>of(members -> {
        members.add("time", event -> Instant.ofEpochMilli(event.getTimeStamp()).toString());
        members.add("level", event -> event.getLevel().toString());
        members.add("logger", ILoggingEvent::getLoggerName);
        members.add("thread", ILoggingEvent::getThreadName);
        members.add("message", event -> LogRedactor.redact(event.getFormattedMessage()));
        members.add("mdc", RedactingJsonLogFormatter::redactedMdc).whenNotEmpty();
        members.add("error", this::redactedStackTrace).whenNotNull();
    }).withNewLineAtEnd();

    public RedactingJsonLogFormatter() {
        throwableConverter.start();
    }

    @Override
    public String format(ILoggingEvent event) {
        return writer.writeToString(event);
    }

    private static Map<String, String> redactedMdc(ILoggingEvent event) {
        Map<String, String> mdc = event.getMDCPropertyMap();
        Map<String, String> out = new TreeMap<>();
        if (mdc != null) {
            mdc.forEach((key, value) -> out.put(key, LogRedactor.redact(value)));
        }
        return out;
    }

    private String redactedStackTrace(ILoggingEvent event) {
        IThrowableProxy proxy = event.getThrowableProxy();
        return proxy == null ? null : LogRedactor.redact(throwableConverter.convert(event));
    }
}
