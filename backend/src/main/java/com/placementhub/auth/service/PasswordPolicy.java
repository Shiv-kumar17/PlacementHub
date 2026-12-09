package com.placementhub.auth.service;

import com.placementhub.common.error.Errors;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Password rules (docs/SECURITY.md §2), following NIST SP 800-63B: favour length over
 * complexity rules, and block known-common passwords.
 *
 * <ul>
 *   <li>At least 10 characters.</li>
 *   <li>At most 72 UTF-8 bytes: BCrypt only uses the first 72 bytes, so longer input would
 *       give a false sense of security (and Spring's encoder rejects it).</li>
 *   <li>Not in the common-password list and not equal to the email's local part.</li>
 * </ul>
 */
@Component
public class PasswordPolicy {

    public static final int MIN_LENGTH = 10;
    public static final int MAX_BYTES = 72;

    private final Set<String> commonPasswords;

    public PasswordPolicy() {
        this.commonPasswords = loadCommonPasswords();
    }

    /** @throws Errors.InvalidInput describing the first rule that fails */
    public void validate(String password, String email) {
        if (password == null || password.codePointCount(0, password.length()) < MIN_LENGTH) {
            throw invalid("must be at least " + MIN_LENGTH + " characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw invalid("must be at most " + MAX_BYTES + " bytes (about 72 plain characters)");
        }
        String lower = password.toLowerCase(Locale.ROOT);
        if (commonPasswords.contains(lower)) {
            throw invalid("is too common; choose a less predictable password");
        }
        if (email != null && email.contains("@")) {
            String localPart = email.substring(0, email.indexOf('@')).toLowerCase(Locale.ROOT);
            if (!localPart.isEmpty() && lower.equals(localPart)) {
                throw invalid("must not be the same as your email address");
            }
        }
    }

    private static Errors.InvalidInput invalid(String message) {
        return new Errors.InvalidInput("password", message);
    }

    private static Set<String> loadCommonPasswords() {
        var resource = new ClassPathResource("security/common-passwords.txt");
        try (var reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            return reader.lines()
                    .map(String::trim)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .map(line -> line.toLowerCase(Locale.ROOT))
                    .collect(Collectors.toUnmodifiableSet());
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load common password list", e);
        }
    }
}
