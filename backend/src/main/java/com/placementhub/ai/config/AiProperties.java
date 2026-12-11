package com.placementhub.ai.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * {@code placementhub.ai.*}.
 *
 * @param provider          {@code mock} (default, rule-based, no network) or later {@code gemini}
 * @param maxBodyChars      email text is cut to this length before any provider sees it (SECURITY.md §6.6)
 * @param assumedTimezone   zone for deadlines written without one ("5 PM"); India by default
 * @param maxOpportunitiesPerEmail guard against runaway output
 */
@Validated
@ConfigurationProperties(prefix = "placementhub.ai")
public record AiProperties(
        @NotBlank String provider,
        @Min(1000) @Max(200_000) int maxBodyChars,
        @NotBlank String assumedTimezone,
        @Min(1) @Max(50) int maxOpportunitiesPerEmail) {
}
