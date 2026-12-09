package com.placementhub.common.logging;

import ch.qos.logback.classic.pattern.ThrowableProxyConverter;
import ch.qos.logback.classic.spi.IThrowableProxy;

/**
 * {@code %redactedEx} in the dev log pattern: the stack trace, redacted. Exception messages
 * can quote user input (e.g. a duplicate-key error naming an email address).
 */
public class RedactingThrowableConverter extends ThrowableProxyConverter {

    @Override
    protected String throwableProxyToString(IThrowableProxy proxy) {
        return LogRedactor.redact(super.throwableProxyToString(proxy));
    }
}
