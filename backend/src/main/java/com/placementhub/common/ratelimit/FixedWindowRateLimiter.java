package com.placementhub.common.ratelimit;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Simple in-memory fixed-window rate limiter: at most {@code limit} hits per key per window.
 *
 * <p>Good enough for a single instance (see ADR-006). If PlacementHub runs on more than one
 * instance, replace this with a shared store (Redis + Bucket4j) behind the same method.
 */
public class FixedWindowRateLimiter {

    /** Upper bound on tracked keys so an attacker rotating IPs cannot exhaust memory. */
    private static final int MAX_TRACKED_KEYS = 50_000;

    private final int limit;
    private final long windowMillis;
    private final Clock clock;
    private final ConcurrentMap<String, Window> windows = new ConcurrentHashMap<>();

    public FixedWindowRateLimiter(int limit, long windowMillis, Clock clock) {
        if (limit <= 0 || windowMillis <= 0) {
            throw new IllegalArgumentException("limit and windowMillis must be positive");
        }
        this.limit = limit;
        this.windowMillis = windowMillis;
        this.clock = clock;
    }

    /** @return 0 if the hit is allowed, otherwise the number of seconds until the window resets. */
    public long tryAcquire(String key) {
        long now = clock.millis();
        long windowStart = now - (now % windowMillis);
        if (windows.size() >= MAX_TRACKED_KEYS) {
            windows.values().removeIf(w -> w.start < windowStart);
        }
        Window window = windows.compute(key, (k, existing) ->
                existing == null || existing.start != windowStart
                        ? new Window(windowStart, 1)
                        : new Window(windowStart, existing.count + 1));
        if (window.count <= limit) {
            return 0;
        }
        long remainingMillis = windowStart + windowMillis - now;
        return Math.max(1, (remainingMillis + 999) / 1000);
    }

    private record Window(long start, int count) {
    }
}
