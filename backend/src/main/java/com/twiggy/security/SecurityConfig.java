package com.twiggy.security;

import com.twiggy.user.TokenService;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.time.Clock;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, TokenService tokens, JsonAuthEntryPoint entryPoint) throws Exception {
        http
                // no cookies and no sessions: every request carries its bearer token,
                // so there is nothing for CSRF to abuse
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(b -> b.disable())
                .formLogin(f -> f.disable())
                .exceptionHandling(e -> e.authenticationEntryPoint(entryPoint))
                .authorizeHttpRequests(auth -> auth
                        // the end of an SSE stream is an internal async dispatch of an already authorized request
                        .dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()
                        .requestMatchers("/api/auth/signup", "/api/auth/login", "/api/eval/token", "/api/health").permitAll()
                        .requestMatchers("/api/**", "/mcp", "/mcp/**").authenticated()
                        .anyRequest().permitAll()) // static frontend files
                .addFilterBefore(new BearerTokenFilter(tokens, entryPoint), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // injected everywhere we need "now", so tests can control time (token expiry, order status)
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
