package com.twiggy.agent;

import com.twiggy.common.ApiException;
import com.twiggy.common.RateLimitConfig;
import com.twiggy.common.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Duration;

@RestController
@RequestMapping("/api/chat")
class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);
    private static final Duration STREAM_LIMIT = Duration.ofMinutes(5);

    private final GenieService genie;
    private final RateLimiter ipLimiter;
    private final RateLimiter userLimiter;

    ChatController(GenieService genie, RateLimiter chatIpLimiter, RateLimiter chatUserLimiter) {
        this.genie = genie;
        this.ipLimiter = chatIpLimiter;
        this.userLimiter = chatUserLimiter;
    }

    record ChatStatus(boolean configured) {}

    @GetMapping("/status")
    ChatStatus status() {
        return new ChatStatus(genie.configured());
    }

    @PostMapping
    SseEmitter chat(@AuthenticationPrincipal Long userId,
                    @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
                    @RequestBody ChatRequest request, HttpServletRequest http) {
        limit(userId, http);
        genie.check(request);
        String token = token(authorization);
        SseEmitter emitter = new SseEmitter(STREAM_LIMIT.toMillis());
        SseSink sink = new SseSink(emitter);
        // the model can take many seconds, so the servlet thread is handed back right away
        Thread.ofVirtual().name("genie-chat").start(() -> {
            try {
                genie.chat(userId, token, request, sink);
            } catch (ApiException e) {
                sink.send(AgentEvent.error(e.getCode(), e.getMessage()));
            } catch (RuntimeException e) {
                log.error("Chat failed", e);
                sink.send(AgentEvent.error("INTERNAL_ERROR", "Something went wrong on our side"));
            } finally {
                sink.finish();
            }
        });
        return emitter;
    }

    @PostMapping("/sync")
    ChatReply chatSync(@AuthenticationPrincipal Long userId,
                       @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
                       @RequestBody ChatRequest request, HttpServletRequest http) {
        limit(userId, http);
        genie.check(request);
        return genie.chat(userId, token(authorization), request, event -> {});
    }

    private void limit(Long userId, HttpServletRequest http) {
        ipLimiter.check(RateLimitConfig.clientIp(http));
        userLimiter.check("user:" + userId);
    }

    // BearerTokenFilter already validated it; Genie forwards it to /mcp. Never logged.
    private static String token(String authorization) {
        return authorization.substring("Bearer ".length()).trim();
    }
}
