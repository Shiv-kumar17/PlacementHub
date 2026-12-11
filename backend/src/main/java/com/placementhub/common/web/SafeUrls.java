package com.placementhub.common.web;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/** The one rule for links that came from emails or users: plain http(s), a host, no credentials. */
public final class SafeUrls {

    public static final int MAX_LENGTH = 2000;

    private SafeUrls() {
    }

    /** @return the normalized URL, or {@code null} if it is not a safe http(s) link. Never fetched. */
    public static String httpOrNull(String value) {
        if (value == null || value.isBlank() || value.length() > MAX_LENGTH) {
            return null;
        }
        try {
            URI uri = new URI(value.strip());
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!scheme.equals("http") && !scheme.equals("https") || uri.getHost() == null || uri.getRawUserInfo() != null) {
                return null;
            }
            return uri.toString();
        } catch (URISyntaxException e) {
            return null;
        }
    }
}
