package com.twiggy.common;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateLimiterTest {

    @Test
    void blocksAfterTheLimitAndForgetsAfterAMinute() {
        Instant start = Instant.parse("2026-12-23T10:00:00Z");
        RateLimiter limiter = new RateLimiter(Clock.fixed(start, ZoneOffset.UTC), 2, "slow down");
        limiter.check("ip");
        limiter.check("ip");
        assertThatThrownBy(() -> limiter.check("ip")).hasMessage("slow down");
        assertThatCode(() -> limiter.check("other-ip")).doesNotThrowAnyException();

        RateLimiter later = new RateLimiter(Clock.offset(Clock.fixed(start, ZoneOffset.UTC), java.time.Duration.ofSeconds(61)), 2, "x");
        assertThatCode(() -> later.check("ip")).doesNotThrowAnyException();
    }
}
