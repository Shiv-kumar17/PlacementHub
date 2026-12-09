package com.placementhub.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.placementhub.TestcontainersConfiguration;
import com.placementhub.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import jakarta.servlet.http.Cookie;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * End-to-end auth flow against a real MySQL (Flyway schema, BCrypt, sessions, lockout).
 * Skipped automatically when Docker is not available.
 */
@Testcontainers(disabledWithoutDocker = true)
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AuthFlowIntegrationTest {

    private static final String PASSWORD = "correct horse battery";

    @Autowired
    MockMvc mvc;
    @Autowired
    UserRepository userRepository;

    @Test
    void registerThenMeThenLogoutThenLoginAgain() throws Exception {
        // Spring Session stores the session in MySQL and identifies it by the SESSION cookie,
        // exactly as a browser would use it, so the test carries that cookie between requests.
        Cookie sessionCookie = mvc.perform(post("/api/v1/auth/register")
                        .with(csrf()).with(fromIp("10.1.0.1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody("Ravi Kumar", "Ravi.Kumar@Example.edu")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("ravi.kumar@example.edu"))
                .andExpect(cookie().httpOnly("SESSION", true))
                .andExpect(cookie().sameSite("SESSION", "Lax"))
                .andReturn().getResponse().getCookie("SESSION");
        assertThat(sessionCookie).isNotNull();

        assertThat(userRepository.findByEmail("ravi.kumar@example.edu"))
                .get().satisfies(u -> assertThat(u.getPasswordHash()).startsWith("$2a$12$"));

        mvc.perform(get("/api/v1/auth/me").cookie(sessionCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Ravi Kumar"));

        mvc.perform(post("/api/v1/auth/logout").cookie(sessionCookie).with(csrf()))
                .andExpect(status().isNoContent());
        // The old cookie must be useless after logout: the session row is gone server-side.
        mvc.perform(get("/api/v1/auth/me").cookie(sessionCookie))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/v1/auth/login").with(csrf()).with(fromIp("10.1.0.1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("ravi.kumar@example.edu", PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    void duplicateRegistrationReturns409() throws Exception {
        mvc.perform(post("/api/v1/auth/register").with(csrf()).with(fromIp("10.1.0.2"))
                        .contentType(MediaType.APPLICATION_JSON).content(registerBody("Meera", "meera@example.edu")))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/auth/register").with(csrf()).with(fromIp("10.1.0.2"))
                        .contentType(MediaType.APPLICATION_JSON).content(registerBody("Meera", "MEERA@example.edu")))
                .andExpect(status().isConflict());
    }

    @Test
    void fiveWrongPasswordsLockTheAccountEvenForTheRightPassword() throws Exception {
        mvc.perform(post("/api/v1/auth/register").with(csrf()).with(fromIp("10.1.0.3"))
                        .contentType(MediaType.APPLICATION_JSON).content(registerBody("Kabir", "kabir@example.edu")))
                .andExpect(status().isCreated());

        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/auth/login").with(csrf()).with(fromIp("10.1.0.4"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody("kabir@example.edu", "wrong-password-" + i)))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/v1/auth/login").with(csrf()).with(fromIp("10.1.0.5"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("kabir@example.edu", PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password."));
    }

    private static String registerBody(String name, String email) {
        return "{\"fullName\":\"" + name + "\",\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}";
    }

    private static String loginBody(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    private static RequestPostProcessor fromIp(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }
}
