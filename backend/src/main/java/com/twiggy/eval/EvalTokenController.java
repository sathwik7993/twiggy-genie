package com.twiggy.eval;

import com.twiggy.user.ProfileInput;
import com.twiggy.user.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

// Contract endpoint for the automated graders. Do not rename it or change its shape:
//   POST /api/eval/token {"diet": "veg", "allergens": ["peanut"], "city": "Bengaluru", "budget": 500}
//   -> 200 {"token": "tg_..."}   (a brand new user every call, usable as the MCP bearer token)
@RestController
public class EvalTokenController {

    private final UserService users;
    private final EvalRateLimiter limiter;

    public EvalTokenController(UserService users, EvalRateLimiter limiter) {
        this.users = users;
        this.limiter = limiter;
    }

    public record EvalTokenRequest(String diet, List<String> allergens, String city, Integer budget) {}

    @PostMapping("/api/eval/token")
    public ResponseEntity<Map<String, String>> token(@RequestBody EvalTokenRequest r,
                                                     HttpServletRequest http) {
        limiter.check(clientIp(http));
        var session = users.createEvalUser(new ProfileInput(r.diet(), r.allergens(), r.city(), null, null, null, r.budget()));
        return ResponseEntity.status(HttpStatus.OK).body(Map.of("token", session.token()));
    }

    // Behind caddy the client ip is in X-Forwarded-For. Take the last entry: that is the one
    // our proxy added; anything before it was sent by the client and can be faked.
    private static String clientIp(HttpServletRequest http) {
        String forwarded = http.getHeader("X-Forwarded-For");
        if (forwarded == null || forwarded.isBlank()) return http.getRemoteAddr();
        String[] parts = forwarded.split(",");
        return parts[parts.length - 1].trim();
    }
}
