package com.placementhub.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Typed binding for {@code placementhub.security.*} in application.yml. */
@Validated
@ConfigurationProperties(prefix = "placementhub.security")
public record SecurityProperties(@NotNull RateLimit rateLimit, @NotNull Login login) {

    public record RateLimit(@Min(1) int authRequestsPerMinute) {
    }

    public record Login(@Min(1) int maxFailedAttempts, @NotNull Duration lockoutDuration) {
    }
}
