package com.twiggy.common;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class RateLimitConfig {

    // public endpoint that creates a user per call
    @Bean
    RateLimiter evalTokenLimiter(Clock clock, @Value("${twiggy.limits.eval-tokens-per-minute:60}") int max) {
        return new RateLimiter(clock, max, "Too many test tokens, wait a minute");
    }

    // every chat message costs LLM tokens; limited per ip so many eval users from one place still share a cap
    @Bean
    RateLimiter chatIpLimiter(Clock clock, @Value("${twiggy.limits.chat-per-ip-per-minute:40}") int max) {
        return new RateLimiter(clock, max, "Too many messages from your network, wait a minute");
    }

    @Bean
    RateLimiter chatUserLimiter(Clock clock, @Value("${twiggy.limits.chat-per-user-per-minute:15}") int max) {
        return new RateLimiter(clock, max, "You are sending messages too fast, wait a minute");
    }

    public static String clientIp(HttpServletRequest http) {
        // behind caddy, the last X-Forwarded-For entry is the one our proxy added; earlier ones can be faked
        String forwarded = http.getHeader("X-Forwarded-For");
        if (forwarded == null || forwarded.isBlank()) return http.getRemoteAddr();
        String[] parts = forwarded.split(",");
        return parts[parts.length - 1].trim();
    }
}
