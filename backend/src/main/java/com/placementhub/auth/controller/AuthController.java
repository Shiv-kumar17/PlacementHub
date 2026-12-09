package com.placementhub.auth.controller;

import com.placementhub.auth.dto.CurrentUserResponse;
import com.placementhub.auth.dto.LoginRequest;
import com.placementhub.auth.dto.RegisterRequest;
import com.placementhub.auth.security.AppUserPrincipal;
import com.placementhub.auth.security.SessionAuthenticator;
import com.placementhub.auth.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Session-based authentication for the SPA. Logout is handled by Spring Security's logout
 * filter at {@code POST /api/v1/auth/logout} (see SecurityConfig).
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final SessionAuthenticator sessionAuthenticator;

    public AuthController(AuthService authService, SessionAuthenticator sessionAuthenticator) {
        this.authService = authService;
        this.sessionAuthenticator = sessionAuthenticator;
    }

    /**
     * Makes sure the XSRF-TOKEN cookie is set. The SPA calls this on start-up and after
     * login/logout (both rotate the token) before sending any POST/PUT/PATCH/DELETE.
     */
    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf(CsrfToken csrfToken) {
        csrfToken.getToken(); // reading the deferred token makes the repository write the cookie
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/register")
    public ResponseEntity<CurrentUserResponse> register(@Valid @RequestBody RegisterRequest body,
            HttpServletRequest request, HttpServletResponse response) {
        Authentication authentication = authService.register(body);
        sessionAuthenticator.establish(authentication, request, response);
        CurrentUserResponse user = authService.currentUser((AppUserPrincipal) authentication.getPrincipal());
        return ResponseEntity.created(URI.create("/api/v1/auth/me")).body(user);
    }

    @PostMapping("/login")
    public CurrentUserResponse login(@Valid @RequestBody LoginRequest body,
            HttpServletRequest request, HttpServletResponse response) {
        Authentication authentication = authService.login(body);
        sessionAuthenticator.establish(authentication, request, response);
        return authService.currentUser((AppUserPrincipal) authentication.getPrincipal());
    }

    @GetMapping("/me")
    public CurrentUserResponse me(@AuthenticationPrincipal AppUserPrincipal principal) {
        return authService.currentUser(principal);
    }
}
