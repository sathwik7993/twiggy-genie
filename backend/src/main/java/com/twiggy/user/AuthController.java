package com.twiggy.user;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final UserService users;
    private final TokenService tokens;

    public AuthController(UserService users, TokenService tokens) {
        this.users = users;
        this.tokens = tokens;
    }

    public record SignupRequest(@NotBlank @Email String email,
                                @NotBlank @Size(min = 8, max = 72) String password, // bcrypt ignores bytes past 72
                                @NotBlank @Size(max = 100) String name,
                                @NotBlank String diet,
                                List<String> allergens,
                                @NotBlank String city,
                                @Size(max = 300) String address,
                                Double lat, Double lng,
                                Integer defaultBudget) {}

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}

    public record ProfileRequest(@NotBlank String diet, List<String> allergens, @NotBlank String city,
                                 @Size(max = 300) String address, Double lat, Double lng,
                                 Integer defaultBudget) {}

    public record SessionResponse(String token, UserView user) {}

    @PostMapping("/auth/signup")
    public ResponseEntity<SessionResponse> signup(@Valid @RequestBody SignupRequest r) {
        var profile = new ProfileInput(r.diet(), r.allergens(), r.city(), r.address(), r.lat(), r.lng(), r.defaultBudget());
        var session = users.signup(r.email(), r.password(), r.name(), profile);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new SessionResponse(session.token(), UserView.of(session.user())));
    }

    @PostMapping("/auth/login")
    public SessionResponse login(@Valid @RequestBody LoginRequest r) {
        var session = users.login(r.email(), r.password());
        return new SessionResponse(session.token(), UserView.of(session.user()));
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Void> logout(@RequestHeader("Authorization") String header) {
        tokens.revoke(header.substring(7).trim());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public UserView me(@AuthenticationPrincipal Long userId) {
        return UserView.of(users.get(userId));
    }

    @PutMapping("/me")
    public UserView updateMe(@AuthenticationPrincipal Long userId, @Valid @RequestBody ProfileRequest r) {
        var profile = new ProfileInput(r.diet(), r.allergens(), r.city(), r.address(), r.lat(), r.lng(), r.defaultBudget());
        return UserView.of(users.updateProfile(userId, profile));
    }
}
