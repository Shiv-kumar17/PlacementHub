package com.placementhub.common.money;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * An amount of money in the API (docs/API.md §1). Stored as integer paise to avoid
 * floating-point rounding; ₹12 LPA = 1,200,000 rupees = 120,000,000 paise.
 * Only INR is supported for now.
 */
public record Money(
        @NotNull @PositiveOrZero @Max(MAX_PAISE) Long amountPaise,
        @NotNull @Pattern(regexp = "INR", message = "only INR is supported") String currency) {

    /** ₹10 crore: far above any campus offer; rejects typos such as an extra few zeros. */
    public static final long MAX_PAISE = 100_000_000_000L;

    public static Money inr(long amountPaise) {
        return new Money(amountPaise, "INR");
    }
}
