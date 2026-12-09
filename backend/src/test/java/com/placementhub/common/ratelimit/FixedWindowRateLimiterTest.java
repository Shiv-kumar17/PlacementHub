package com.placementhub.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.placementhub.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class FixedWindowRateLimiterTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-09T10:00:00Z"));
    private final FixedWindowRateLimiter limiter = new FixedWindowRateLimiter(3, 60_000, clock);

    @Test
    void allowsUpToLimitThenRejectsWithRetryAfter() {
        assertThat(limiter.tryAcquire("1.2.3.4")).isZero();
        assertThat(limiter.tryAcquire("1.2.3.4")).isZero();
        assertThat(limiter.tryAcquire("1.2.3.4")).isZero();

        clock.advance(Duration.ofSeconds(15));
        assertThat(limiter.tryAcquire("1.2.3.4")).isEqualTo(45);
    }

    @Test
    void keysAreIndependent() {
        for (int i = 0; i < 3; i++) {
            limiter.tryAcquire("1.1.1.1");
        }
        assertThat(limiter.tryAcquire("1.1.1.1")).isPositive();
        assertThat(limiter.tryAcquire("2.2.2.2")).isZero();
    }

    @Test
    void newWindowResetsTheCount() {
        for (int i = 0; i < 4; i++) {
            limiter.tryAcquire("1.2.3.4");
        }
        clock.advance(Duration.ofMinutes(1));
        assertThat(limiter.tryAcquire("1.2.3.4")).isZero();
    }

    @Test
    void rejectsInvalidConfiguration() {
        assertThatThrownBy(() -> new FixedWindowRateLimiter(0, 60_000, clock))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
