package com.placementhub.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Registers throwaway students in integration tests and returns their SESSION cookie. */
public final class TestAccounts {

    // Each registration comes from a different fake IP so the per-IP auth rate limit never interferes.
    private static final AtomicInteger NEXT_IP = new AtomicInteger(1);

    private TestAccounts() {
    }

    public static Cookie registerNewStudent(MockMvc mvc) throws Exception {
        String email = "student-" + UUID.randomUUID() + "@example.edu";
        int n = NEXT_IP.getAndIncrement();
        String ip = "10.77." + (n / 250) + "." + (n % 250 + 1);
        Cookie cookie = mvc.perform(post("/api/v1/auth/register").with(csrf())
                        .with(request -> {
                            request.setRemoteAddr(ip);
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Test Student\",\"email\":\"" + email
                                + "\",\"password\":\"correct horse battery\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getCookie("SESSION");
        if (cookie == null) {
            throw new IllegalStateException("registration did not set a SESSION cookie");
        }
        return cookie;
    }
}
