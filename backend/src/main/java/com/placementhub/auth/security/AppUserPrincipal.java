package com.placementhub.auth.security;

import com.placementhub.auth.domain.Role;
import com.placementhub.auth.domain.User;
import com.placementhub.auth.domain.UserStatus;
import java.io.Serial;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * The authenticated user as stored in the HTTP session.
 *
 * <p>Kept deliberately small because Spring Session serializes it into the database on every
 * request. It carries only identifiers and the role; anything else (name, profile) is loaded
 * fresh from the database when needed, so it never goes stale. The password hash is erased
 * right after authentication ({@link CredentialsContainer}).
 */
public final class AppUserPrincipal implements UserDetails, CredentialsContainer {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Long userId;
    private final String publicId;
    private final String email;
    private final Role role;
    private final boolean enabled;
    private final boolean locked;
    private String passwordHash;

    private AppUserPrincipal(Long userId, String publicId, String email, Role role,
            boolean enabled, boolean locked, String passwordHash) {
        this.userId = userId;
        this.publicId = publicId;
        this.email = email;
        this.role = role;
        this.enabled = enabled;
        this.locked = locked;
        this.passwordHash = passwordHash;
    }

    public static AppUserPrincipal from(User user, Instant now) {
        return new AppUserPrincipal(user.getId(), user.getPublicId(), user.getEmail(), user.getRole(),
                user.getStatus() == UserStatus.ACTIVE, user.isLockedAt(now), user.getPasswordHash());
    }

    public Long getUserId() {
        return userId;
    }

    public String getPublicId() {
        return publicId;
    }

    public Role getRole() {
        return role;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonLocked() {
        return !locked;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public void eraseCredentials() {
        passwordHash = null;
    }
}
