package com.placementhub.auth.service;

import java.util.Locale;

/** Single place that defines how emails are compared: trimmed and lower-cased. */
public final class EmailNormalizer {

    private EmailNormalizer() {
    }

    public static String normalize(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
