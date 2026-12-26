package com.twiggy.user;

import com.twiggy.common.ApiException;
import com.twiggy.common.Cities;
import com.twiggy.common.Geo;
import com.twiggy.guardrail.Allergens;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UserService {

    // a delivery point must be inside the city we deliver in
    static final double MAX_KM_FROM_CITY_CENTRE = 30;

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final TokenService tokens;

    public UserService(UserRepository users, PasswordEncoder passwords, TokenService tokens) {
        this.users = users;
        this.passwords = passwords;
        this.tokens = tokens;
    }

    public record Session(String token, User user) {}

    @Transactional
    public Session signup(String email, String password, String name, ProfileInput profile) {
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("EMAIL_TAKEN", "An account with this email already exists", null);
        }
        User user = new User(email.trim().toLowerCase(), passwords.encode(password), name.trim());
        applyProfile(user, profile);
        users.save(user);
        return new Session(tokens.issue(user.getId()), user);
    }

    @Transactional
    public Session login(String email, String password) {
        User user = users.findByEmailIgnoreCase(email.trim())
                .filter(u -> u.getPasswordHash() != null && passwords.matches(password, u.getPasswordHash()))
                // same message for "no such user" and "wrong password", so emails cannot be probed
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED,
                        "INVALID_CREDENTIALS", "Email or password is wrong"));
        return new Session(tokens.issue(user.getId()), user);
    }

    // POST /api/eval/token: a fresh throwaway user per call, no password
    @Transactional
    public Session createEvalUser(ProfileInput profile) {
        String id = UUID.randomUUID().toString().substring(0, 8);
        User user = new User("eval-" + id + "@eval.twiggy.local", null, "Eval user " + id);
        applyProfile(user, profile);
        users.save(user);
        return new Session(tokens.issue(user.getId()), user);
    }

    @Transactional(readOnly = true)
    public User get(Long userId) {
        return users.findById(userId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
    }

    // The user row exists even before the first cart. Hold it until the caller's
    // transaction ends so edits, profile changes and checkout see each other in order.
    @Transactional(propagation = Propagation.MANDATORY)
    public User lockForUpdate(long userId) {
        return users.findLockedById(userId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
    }

    @Transactional
    public User updateProfile(Long userId, ProfileInput profile) {
        User user = lockForUpdate(userId);
        applyProfile(user, profile);
        return user;
    }

    private void applyProfile(User user, ProfileInput p) {
        Diet diet;
        try {
            diet = Diet.fromCode(p.diet());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("INVALID_DIET", "diet must be one of veg, eggetarian, jain, nonveg");
        }
        String city = Cities.canonical(p.city()).orElseThrow(() -> ApiException.badRequest("UNSUPPORTED_CITY",
                "Twiggy delivers in " + String.join(", ", Cities.all())));
        if (p.defaultBudget() != null && p.defaultBudget() <= 0) {
            throw ApiException.badRequest("INVALID_BUDGET", "budget must be a positive number of rupees");
        }

        Cities.Point centre = Cities.centre(city);
        double lat = p.lat() != null ? p.lat() : centre.lat();
        double lng = p.lng() != null ? p.lng() : centre.lng();
        if (!Double.isFinite(lat) || !Double.isFinite(lng) || Math.abs(lat) > 90 || Math.abs(lng) > 180
                || Geo.distanceKm(lat, lng, centre.lat(), centre.lng()) > MAX_KM_FROM_CITY_CENTRE) {
            throw ApiException.badRequest("ADDRESS_OUTSIDE_CITY", "Delivery location is not inside " + city);
        }
        String address = p.address() == null || p.address().isBlank() ? city + " city centre" : p.address().trim();

        user.updateProfile(diet, Allergens.normalise(p.allergens()), city, address, lat, lng, p.defaultBudget());
    }
}
