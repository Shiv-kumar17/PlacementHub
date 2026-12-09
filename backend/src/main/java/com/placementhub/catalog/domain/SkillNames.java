package com.placementhub.catalog.domain;

import java.util.Locale;

/** How skill names are compared: trimmed, lower-case, internal whitespace collapsed. */
public final class SkillNames {

    private SkillNames() {
    }

    public static String normalize(String name) {
        if (name == null) {
            return null;
        }
        return name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
