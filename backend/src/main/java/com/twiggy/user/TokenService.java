package com.twiggy.user;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

// Opaque bearer tokens. The client gets "tg_<random>", the db only stores its sha-256.
// Same token works for the web app and as the MCP bearer token.
@Service
public class TokenService {

    private static final String PREFIX = "tg_";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AuthTokenRepository tokens;
    private final Clock clock;
    private final Duration lifetime;

    public TokenService(AuthTokenRepository tokens, Clock clock,
                        @Value("${twiggy.auth.token-days:30}") int tokenDays) {
        this.tokens = tokens;
        this.clock = clock;
        this.lifetime = Duration.ofDays(tokenDays);
    }

    @Transactional
    public String issue(Long userId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(new AuthToken(hash(token), userId, Instant.now(clock).plus(lifetime)));
        return token;
    }

    // returns the user id if the token is known and not expired
    @Transactional(readOnly = true)
    public Optional<Long> resolve(String token) {
        if (token == null || !token.startsWith(PREFIX)) return Optional.empty();
        return tokens.findById(hash(token))
                .filter(t -> !t.isExpired(Instant.now(clock)))
                .map(AuthToken::getUserId);
    }

    @Transactional
    public void revoke(String token) {
        if (token != null) tokens.deleteById(hash(token));
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
