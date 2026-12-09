package com.placementhub.auth.dto;

import com.placementhub.auth.domain.Role;
import com.placementhub.auth.domain.User;

/** What the frontend needs about the signed-in user. Never includes hashes or internal ids. */
public record CurrentUserResponse(String id, String email, String fullName, Role role, boolean emailVerified) {

    public static CurrentUserResponse from(User user) {
        return new CurrentUserResponse(user.getPublicId(), user.getEmail(), user.getFullName(),
                user.getRole(), user.isEmailVerified());
    }
}
