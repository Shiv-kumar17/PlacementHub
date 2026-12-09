package com.placementhub.common.logging;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Masks personal data and secrets in log text (docs/SECURITY.md §11). This is a safety net:
 * code should not log such data in the first place, but a stray exception message (for
 * example a constraint violation quoting an email address) must not leak into the logs.
 *
 * <p>What is masked:
 * <ul>
 *   <li>email addresses: {@code asha@example.edu} → {@code a***@example.edu}</li>
 *   <li>{@code Authorization}/{@code Bearer} values, and {@code password=}, {@code token=},
 *       {@code secret=}, {@code api_key=} style key/value pairs</li>
 *   <li>JWTs, and unbroken runs of 40+ base64-style characters that mix upper case, lower case
 *       and digits (OAuth tokens, API keys); long lower-case URL paths are kept</li>
 * </ul>
 * ULIDs (26 chars) and UUID request ids (36 chars) are deliberately left intact so logs
 * stay correlatable.
 */
public final class LogRedactor {

    static final String MASK = "[REDACTED]";

    private static final Pattern EMAIL =
            Pattern.compile("\\b([A-Za-z0-9])[A-Za-z0-9._%+-]*@([A-Za-z0-9.-]+\\.[A-Za-z]{2,})\\b");
    private static final Pattern AUTH_HEADER =
            Pattern.compile("(?i)\\b(authorization\\s*[:=]\\s*)(?:bearer\\s+|basic\\s+)?\\S+");
    private static final Pattern BEARER = Pattern.compile("(?i)\\b(bearer\\s+)\\S+");
    private static final Pattern SECRET_PAIR = Pattern.compile(
            "(?i)\\b((?:password|passwd|pwd|secret|token|access_token|refresh_token|id_token|api[_-]?key|client_secret)"
                    + "\"?\\s*[:=]\\s*\"?)[^\\s\",&}]+");
    private static final Pattern JWT = Pattern.compile("\\beyJ[A-Za-z0-9_-]{5,}\\.[A-Za-z0-9_-]{5,}\\.[A-Za-z0-9_-]*");
    private static final Pattern LONG_TOKEN = Pattern.compile("[A-Za-z0-9+/_-]{40,}={0,2}");

    private LogRedactor() {
    }

    public static String redact(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String out = AUTH_HEADER.matcher(text).replaceAll("$1" + MASK);
        out = BEARER.matcher(out).replaceAll("$1" + MASK);
        out = SECRET_PAIR.matcher(out).replaceAll("$1" + MASK);
        out = JWT.matcher(out).replaceAll(MASK);
        out = LONG_TOKEN.matcher(out).replaceAll(m -> looksRandom(m.group()) ? MASK : Matcher.quoteReplacement(m.group()));
        Matcher email = EMAIL.matcher(out);
        return email.replaceAll(m -> Matcher.quoteReplacement(m.group(1) + "***@" + m.group(2)));
    }

    /** Random secrets mix upper case, lower case and digits; URL paths and words usually don't. */
    private static boolean looksRandom(String run) {
        return run.chars().anyMatch(Character::isUpperCase)
                && run.chars().anyMatch(Character::isLowerCase)
                && run.chars().anyMatch(Character::isDigit);
    }
}
