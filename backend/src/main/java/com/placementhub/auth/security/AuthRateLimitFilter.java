package com.placementhub.auth.security;

import com.placementhub.common.error.Errors;
import com.placementhub.common.ratelimit.FixedWindowRateLimiter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Limits login and registration attempts per client IP to slow down password guessing.
 * Per-account lockout (in {@code AuthService}) complements this for distributed attacks.
 *
 * <p>Uses {@code getRemoteAddr()} only. {@code X-Forwarded-For} is not trusted until a
 * reverse proxy is configured (Phase 6), because clients can forge it.
 */
public class AuthRateLimitFilter extends OncePerRequestFilter {

    static final Set<String> LIMITED_PATHS = Set.of("/api/v1/auth/login", "/api/v1/auth/register");

    private final FixedWindowRateLimiter rateLimiter;
    private final HandlerExceptionResolver exceptionResolver;

    public AuthRateLimitFilter(FixedWindowRateLimiter rateLimiter, HandlerExceptionResolver exceptionResolver) {
        this.rateLimiter = rateLimiter;
        this.exceptionResolver = exceptionResolver;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || !LIMITED_PATHS.contains(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long retryAfter = rateLimiter.tryAcquire(request.getRemoteAddr());
        if (retryAfter > 0) {
            exceptionResolver.resolveException(request, response, null, new Errors.TooManyRequests(retryAfter));
            return;
        }
        chain.doFilter(request, response);
    }
}
