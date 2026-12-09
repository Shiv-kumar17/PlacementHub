package com.placementhub.auth.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.placementhub.audit.AuditService;
import com.placementhub.auth.domain.Role;
import com.placementhub.auth.domain.User;
import com.placementhub.auth.dto.CurrentUserResponse;
import com.placementhub.auth.security.AppUserPrincipal;
import com.placementhub.auth.security.SessionAuthenticator;
import com.placementhub.auth.service.AuthService;
import com.placementhub.common.error.Errors;
import com.placementhub.common.time.TimeConfig;
import com.placementhub.config.SecurityConfig;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Web-layer tests: security rules, CSRF, validation, error format and headers.
 * The service is mocked; the full flow against MySQL is in AuthFlowIntegrationTest.
 */
@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, SessionAuthenticator.class, TimeConfig.class})
class AuthControllerWebMvcTest {

    private static final String PROBLEM_JSON = "application/problem+json";
    private static final CurrentUserResponse ASHA =
            new CurrentUserResponse("01JF3Q8K0000000000000000AA", "asha@example.edu", "Asha Sharma", Role.STUDENT, false);

    @Autowired
    MockMvc mvc;

    @MockitoBean
    AuthService authService;
    @MockitoBean
    AuditService auditService;
    @MockitoBean
    UserDetailsService userDetailsService;

    @Test
    void meWithoutSessionReturns401ProblemJson() throws Exception {
        mvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:placementhub:problem:unauthorized"))
                .andExpect(jsonPath("$.requestId").value(notNullValue()));
    }

    @Test
    void meWithSessionReturnsCurrentUser() throws Exception {
        when(authService.currentUser(any())).thenReturn(ASHA);

        mvc.perform(get("/api/v1/auth/me").with(signedIn()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("asha@example.edu"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void stateChangingRequestWithoutCsrfTokenIsRejected() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"asha@example.edu\",\"password\":\"x\"}"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON));
    }

    @Test
    // spring-security-test's csrf() post-processor permanently wraps the shared CsrfFilter
    // repository once used, so earlier tests would hide the real cookie behaviour. Fresh context.
    @DirtiesContext(methodMode = DirtiesContext.MethodMode.BEFORE_METHOD)
    void csrfEndpointSetsReadableXsrfCookie() throws Exception {
        mvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isNoContent())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andExpect(cookie().httpOnly("XSRF-TOKEN", false));
    }

    @Test
    void registerValidatesBody() throws Exception {
        mvc.perform(post("/api/v1/auth/register").with(csrf()).with(fromIp("10.0.0.1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\" \",\"email\":\"not-an-email\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.errors[*].field", hasItem("fullName")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("email")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("password")));
    }

    @Test
    void registerReturnsPolicyErrorForWeakPassword() throws Exception {
        when(authService.register(any())).thenThrow(new Errors.InvalidInput("password", "is too common"));

        mvc.perform(post("/api/v1/auth/register").with(csrf()).with(fromIp("10.0.0.2"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Asha\",\"email\":\"asha@example.edu\",\"password\":\"password123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("password"));
    }

    @Test
    void registerCreatesSessionAndReturns201() throws Exception {
        when(authService.register(any())).thenReturn(authenticatedToken());
        when(authService.currentUser(any())).thenReturn(ASHA);

        mvc.perform(post("/api/v1/auth/register").with(csrf()).with(fromIp("10.0.0.3"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Asha\",\"email\":\"asha@example.edu\",\"password\":\"correct horse battery\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/auth/me"))
                .andExpect(request().sessionAttribute("SPRING_SECURITY_CONTEXT", notNullValue()));
    }

    @Test
    void failedLoginReturnsGeneric401() throws Exception {
        when(authService.login(any())).thenThrow(new Errors.Unauthorized("Invalid email or password."));

        mvc.perform(post("/api/v1/auth/login").with(csrf()).with(fromIp("10.0.0.4"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"asha@example.edu\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password."));
    }

    @Test
    void loginIsRateLimitedPerIp() throws Exception {
        when(authService.login(any())).thenThrow(new Errors.Unauthorized("Invalid email or password."));
        String body = "{\"email\":\"asha@example.edu\",\"password\":\"wrong-password\"}";

        for (int i = 0; i < 10; i++) {
            mvc.perform(post("/api/v1/auth/login").with(csrf()).with(fromIp("10.9.9.9"))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/v1/auth/login").with(csrf()).with(fromIp("10.9.9.9"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.type").value("urn:placementhub:problem:rate-limited"));
    }

    @Test
    void logoutReturns204() throws Exception {
        mvc.perform(post("/api/v1/auth/logout").with(csrf()).with(signedIn()))
                .andExpect(status().isNoContent());
    }

    @Test
    void responsesCarrySecurityHeadersAndRequestId() throws Exception {
        mvc.perform(get("/api/v1/auth/me"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().exists("Content-Security-Policy"))
                .andExpect(header().exists("X-Request-Id"));
    }

    private static RequestPostProcessor signedIn() {
        return authentication(authenticatedToken());
    }

    private static UsernamePasswordAuthenticationToken authenticatedToken() {
        AppUserPrincipal principal = AppUserPrincipal.from(
                User.newStudent("asha@example.edu", "Asha Sharma", null), Instant.parse("2026-12-09T10:00:00Z"));
        return UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    }

    private static RequestPostProcessor fromIp(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }
}
