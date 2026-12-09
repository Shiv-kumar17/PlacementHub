package com.placementhub.auth.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Adds the signed-in user's <em>internal numeric</em> id to the logging MDC as {@code userId},
 * so a request's log lines can be tied to an account without logging the email address.
 *
 * <p>Registered without an explicit order, so it runs after Spring Security's filter chain
 * has loaded the session's security context.
 */
@Component
public class UserIdMdcFilter extends OncePerRequestFilter {

    public static final String MDC_KEY = "userId";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean added = false;
        if (authentication != null && authentication.getPrincipal() instanceof AppUserPrincipal principal) {
            MDC.put(MDC_KEY, String.valueOf(principal.getUserId()));
            added = true;
        }
        try {
            chain.doFilter(request, response);
        } finally {
            if (added) {
                MDC.remove(MDC_KEY);
            }
        }
    }
}
