package com.placementhub.auth.service;

import com.placementhub.audit.AuditAction;
import com.placementhub.audit.AuditService;
import com.placementhub.auth.domain.User;
import com.placementhub.auth.dto.CurrentUserResponse;
import com.placementhub.auth.dto.LoginRequest;
import com.placementhub.auth.dto.RegisterRequest;
import com.placementhub.auth.repository.UserRepository;
import com.placementhub.auth.security.AppUserPrincipal;
import com.placementhub.common.error.Errors;
import com.placementhub.config.SecurityProperties;
import java.time.Clock;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registration and password login. Session handling stays in the web layer
 * ({@code SessionAuthenticator}); this class only decides who the user is.
 */
@Service
public class AuthService {

    /** One message for every login failure, so attackers cannot tell which emails exist. */
    static final String INVALID_CREDENTIALS = "Invalid email or password.";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final AuthenticationManager authenticationManager;
    private final AuditService auditService;
    private final SecurityProperties securityProperties;
    private final Clock clock;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, PasswordPolicy passwordPolicy,
            AuthenticationManager authenticationManager, AuditService auditService,
            SecurityProperties securityProperties, Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.authenticationManager = authenticationManager;
        this.auditService = auditService;
        this.securityProperties = securityProperties;
        this.clock = clock;
    }

    /** Creates a student account and returns an authenticated token for it (auto-login). */
    @Transactional
    public Authentication register(RegisterRequest request) {
        String email = EmailNormalizer.normalize(request.email());
        passwordPolicy.validate(request.password(), email);
        // Known trade-off: this reveals that an email is registered. Acceptable until email
        // verification exists (then: always answer "check your inbox"). See SECURITY.md.
        if (userRepository.existsByEmail(email)) {
            throw new Errors.Conflict("An account with this email already exists.");
        }
        User user = User.newStudent(email, request.fullName().trim(), passwordEncoder.encode(request.password()));
        try {
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Two concurrent registrations with the same email: the unique key decides.
            throw new Errors.Conflict("An account with this email already exists.");
        }
        auditService.record(user.getId(), AuditAction.REGISTER);
        AppUserPrincipal principal = AppUserPrincipal.from(user, clock.instant());
        principal.eraseCredentials();
        return UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    }

    /**
     * Verifies email + password. Locked, disabled, unknown and wrong-password cases all
     * produce the same error to the client; the real reason is only visible in the audit log.
     */
    public Authentication login(LoginRequest request) {
        String email = EmailNormalizer.normalize(request.email());
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, request.password()));
        } catch (AuthenticationException e) {
            recordFailedLogin(email);
            throw new Errors.Unauthorized(INVALID_CREDENTIALS);
        }
        AppUserPrincipal principal = (AppUserPrincipal) authentication.getPrincipal();
        recordSuccessfulLogin(principal.getUserId());
        return authentication;
    }

    @Transactional(readOnly = true)
    public CurrentUserResponse currentUser(AppUserPrincipal principal) {
        return userRepository.findById(principal.getUserId())
                .map(CurrentUserResponse::from)
                .orElseThrow(() -> new Errors.Unauthorized("Your session is no longer valid."));
    }

    // Not @Transactional: called from login() in the same class, where Spring's proxy-based
    // transactions would not apply anyway. Each repository call runs in its own transaction.
    void recordFailedLogin(String email) {
        userRepository.findByEmail(email).ifPresentOrElse(user -> {
            boolean wasLocked = user.isLockedAt(clock.instant());
            user.registerFailedLogin(clock.instant(),
                    securityProperties.login().maxFailedAttempts(),
                    securityProperties.login().lockoutDuration());
            userRepository.save(user);
            auditService.record(user.getId(), AuditAction.LOGIN_FAILURE);
            if (!wasLocked && user.isLockedAt(clock.instant())) {
                auditService.record(user.getId(), AuditAction.ACCOUNT_LOCKED);
            }
        }, () -> auditService.record(null, AuditAction.LOGIN_FAILURE));
    }

    void recordSuccessfulLogin(Long userId) {
        userRepository.findById(userId).ifPresent(user -> {
            user.registerSuccessfulLogin(clock.instant());
            userRepository.save(user);
        });
        auditService.record(userId, AuditAction.LOGIN_SUCCESS);
    }
}
