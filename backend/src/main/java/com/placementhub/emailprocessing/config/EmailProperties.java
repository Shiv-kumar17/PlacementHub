package com.placementhub.emailprocessing.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

/**
 * {@code placementhub.email.*}.
 *
 * @param maxBodyChars  largest email body accepted (the AI only ever sees the first {@code placementhub.ai.max-body-chars})
 * @param pastePerHour  per-student limit on pasted emails (docs/API.md: AI-backed endpoints, 20/hour)
 */
@Validated
@ConfigurationProperties(prefix = "placementhub.email")
public record EmailProperties(@Min(1000) @Max(1_000_000) int maxBodyChars, @Min(1) int pastePerHour) {

    @Configuration
    @EnableConfigurationProperties(EmailProperties.class)
    static class Registration {
    }
}
