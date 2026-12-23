package com.twiggy.common;

import org.springframework.http.HttpStatus;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Sliding one-minute window per key (an ip or a user id), in memory. Fine for one instance;
// several instances would need a shared store like Redis.
public class RateLimiter {

    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private final Clock clock;
    private final int maxPerMinute;
    private final String message;

    public RateLimiter(Clock clock, int maxPerMinute, String message) {
        this.clock = clock;
        this.maxPerMinute = maxPerMinute;
        this.message = message;
    }

    public void check(String key) {
        long now = clock.millis();
        Deque<Long> window = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() > 60_000) window.pollFirst();
            if (window.size() >= maxPerMinute) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", message);
            }
            window.addLast(now);
        }
    }
}
