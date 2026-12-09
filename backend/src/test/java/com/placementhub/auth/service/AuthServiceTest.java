package com.placementhub.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.placementhub.audit.AuditAction;
import com.placementhub.audit.AuditService;
import com.placementhub.auth.domain.Role;
import com.placementhub.auth.domain.User;
import com.placementhub.auth.dto.LoginRequest;
import com.placementhub.auth.dto.RegisterRequest;
import com.placementhub.auth.repository.UserRepository;
import com.placementhub.auth.security.AppUserPrincipal;
import com.placementhub.common.error.Errors;
import com.placementhub.config.SecurityProperties;
import com.placementhub.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String STRONG_PASSWORD = "correct horse battery";

    @Mock
    UserRepository userRepository;
    @Mock
    PasswordEncoder passwordEncoder;
    @Mock
    AuthenticationManager authenticationManager;
    @Mock
    AuditService auditService;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-09T10:00:00Z"));
    private AuthService authService;

    @BeforeEach
    void setUp() {
        var properties = new SecurityProperties(new SecurityProperties.RateLimit(10),
                new SecurityProperties.Login(5, Duration.ofMinutes(15)));
        authService = new AuthService(userRepository, passwordEncoder, new PasswordPolicy(),
                authenticationManager, auditService, properties, clock);
    }

    @Test
    void registerNormalizesEmailHashesPasswordAndReturnsAuthenticatedStudent() {
        when(userRepository.existsByEmail("asha@example.edu")).thenReturn(false);
        when(passwordEncoder.encode(STRONG_PASSWORD)).thenReturn("$2a$12$hash");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        Authentication auth = authService.register(new RegisterRequest("  Asha Sharma ", "  Asha@Example.EDU ", STRONG_PASSWORD));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("asha@example.edu");
        assertThat(saved.getValue().getFullName()).isEqualTo("Asha Sharma");
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("$2a$12$hash");
        assertThat(saved.getValue().getRole()).isEqualTo(Role.STUDENT);
        assertThat(saved.getValue().getPublicId()).hasSize(26);

        assertThat(auth.isAuthenticated()).isTrue();
        AppUserPrincipal principal = (AppUserPrincipal) auth.getPrincipal();
        assertThat(principal.getPassword()).as("hash must not live in the session").isNull();
        verify(auditService).record(any(), eq(AuditAction.REGISTER));
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmail("asha@example.edu")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("Asha", "asha@example.edu", STRONG_PASSWORD)))
                .isInstanceOf(Errors.Conflict.class);
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void registerRejectsWeakPasswordBeforeTouchingDatabase() {
        assertThatThrownBy(() -> authService.register(new RegisterRequest("Asha", "asha@example.edu", "password123")))
                .isInstanceOf(Errors.InvalidInput.class);
        verify(userRepository, never()).existsByEmail(any());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void wrongPasswordGivesGenericErrorAndCountsFailure() {
        User user = User.newStudent("asha@example.edu", "Asha", "$2a$12$hash");
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));
        when(userRepository.findByEmail("asha@example.edu")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("ASHA@example.edu", "wrong-password")))
                .isInstanceOf(Errors.Unauthorized.class)
                .hasMessage(AuthService.INVALID_CREDENTIALS);

        assertThat(user.getFailedLoginCount()).isEqualTo(1);
        verify(auditService).record(any(), eq(AuditAction.LOGIN_FAILURE));
    }

    @Test
    void fifthConsecutiveFailureLocksAccountForFifteenMinutes() {
        User user = User.newStudent("asha@example.edu", "Asha", "$2a$12$hash");
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));
        when(userRepository.findByEmail("asha@example.edu")).thenReturn(Optional.of(user));

        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> authService.login(new LoginRequest("asha@example.edu", "wrong-password")))
                    .isInstanceOf(Errors.Unauthorized.class);
        }

        assertThat(user.isLockedAt(clock.instant())).isTrue();
        assertThat(user.getLockedUntil()).isEqualTo(Instant.parse("2026-12-09T10:15:00Z"));
        verify(auditService).record(any(), eq(AuditAction.ACCOUNT_LOCKED));

        clock.advance(Duration.ofMinutes(15));
        assertThat(user.isLockedAt(clock.instant())).as("lock expires exactly at lockedUntil").isFalse();
    }

    @Test
    void unknownEmailGivesSameGenericError() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));
        when(userRepository.findByEmail("nobody@example.edu")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody@example.edu", "whatever-password")))
                .isInstanceOf(Errors.Unauthorized.class)
                .hasMessage(AuthService.INVALID_CREDENTIALS);
        verify(auditService).record(isNull(), eq(AuditAction.LOGIN_FAILURE));
    }

    @Test
    void successfulLoginResetsFailureCounter() {
        User user = User.newStudent("asha@example.edu", "Asha", "$2a$12$hash");
        user.registerFailedLogin(clock.instant(), 5, Duration.ofMinutes(15));
        AppUserPrincipal principal = AppUserPrincipal.from(user, clock.instant());
        when(authenticationManager.authenticate(any())).thenReturn(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
        when(userRepository.findById(any())).thenReturn(Optional.of(user));

        authService.login(new LoginRequest("asha@example.edu", STRONG_PASSWORD));

        assertThat(user.getFailedLoginCount()).isZero();
        assertThat(user.getLastLoginAt()).isEqualTo(clock.instant());
        verify(auditService).record(any(), eq(AuditAction.LOGIN_SUCCESS));
    }
}
