package com.twiggy.eval;

import com.twiggy.common.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// The token endpoint is public and creates a user per call, so cap it per IP to stop
// someone filling the database. Sliding window, in memory; fine for one instance.
@Component
public class EvalRateLimiter {

    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private final Clock clock;
    private final int maxPerMinute;

    public EvalRateLimiter(Clock clock, @Value("${twiggy.eval.max-tokens-per-minute:60}") int maxPerMinute) {
        this.clock = clock;
        this.maxPerMinute = maxPerMinute;
    }

    public void check(String ip) {
        long now = clock.millis();
        Deque<Long> window = hits.computeIfAbsent(ip, k -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() > 60_000) window.pollFirst();
            if (window.size() >= maxPerMinute) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Too many test tokens, wait a minute");
            }
            window.addLast(now);
        }
    }
}
