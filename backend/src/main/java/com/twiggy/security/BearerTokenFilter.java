package com.twiggy.security;

import com.twiggy.user.TokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

// Reads "Authorization: Bearer tg_..." and, if the token is valid, marks the request as
// that user. The principal is just the user id; services load the user from it.
public class BearerTokenFilter extends OncePerRequestFilter {

    private final TokenService tokens;
    private final JsonAuthEntryPoint entryPoint;

    public BearerTokenFilter(TokenService tokens, JsonAuthEntryPoint entryPoint) {
        this.tokens = tokens;
        this.entryPoint = entryPoint;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header == null || !header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            chain.doFilter(request, response);
            return;
        }
        Optional<Long> userId = tokens.resolve(header.substring(7).trim());
        if (userId.isEmpty()) {
            // a token was sent but it is wrong or expired: fail now, do not fall back to anonymous
            entryPoint.write(response, "INVALID_TOKEN", "Token is invalid or expired");
            return;
        }
        var auth = new UsernamePasswordAuthenticationToken(userId.get(), null, List.of());
        SecurityContextHolder.getContext().setAuthentication(auth);
        chain.doFilter(request, response);
    }
}
