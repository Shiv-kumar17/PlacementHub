package com.placementhub.common;

import com.github.f4b6a3.ulid.UlidCreator;

/**
 * Generates public identifiers exposed in URLs and API responses.
 *
 * <p>ULIDs are 26-character, URL-safe, roughly time-ordered and not guessable, so API
 * consumers cannot enumerate other users' resources the way they could with sequential
 * numeric ids. The numeric primary key stays internal.
 */
public final class PublicIds {

    public static final int LENGTH = 26;

    private PublicIds() {
    }

    public static String newId() {
        return UlidCreator.getMonotonicUlid().toString();
    }
}
