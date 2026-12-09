package com.placementhub.common.error;

import java.util.Objects;

/**
 * Optimistic concurrency for PUT requests. The client sends back the {@code version} it last
 * read; if the stored version has moved on, someone else (another tab, another device) saved
 * in between, and we refuse instead of silently overwriting their change ("lost update").
 */
public final class Versions {

    private Versions() {
    }

    /**
     * @param stored the current version, or null if the resource does not exist yet
     * @param fromClient the version the client last read, or null to skip the check
     */
    public static void requireCurrent(Integer stored, Integer fromClient) {
        if (stored != null && fromClient != null && !Objects.equals(stored, fromClient)) {
            throw new Errors.Conflict("This was changed somewhere else after you loaded it. Reload and try again.");
        }
    }
}
