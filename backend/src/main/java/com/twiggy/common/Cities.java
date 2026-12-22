package com.twiggy.common;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

// Twiggy delivers in these six cities only. Centres are used as the delivery point
// when a user gives a city but no exact location (eval users, quick signup).
public final class Cities {

    public record Point(double lat, double lng) {}

    private static final Map<String, Point> CENTRES = Map.of(
            "Bengaluru", new Point(12.9716, 77.5946),
            "Mumbai", new Point(19.0760, 72.8777),
            "Delhi", new Point(28.6139, 77.2090),
            "Hyderabad", new Point(17.3850, 78.4867),
            "Chennai", new Point(13.0827, 80.2707),
            "Pune", new Point(18.5204, 73.8567));

    private static final Map<String, String> ALIASES = Map.of(
            "bangalore", "Bengaluru",
            "bombay", "Mumbai",
            "new delhi", "Delhi",
            "madras", "Chennai");

    private Cities() {}

    // "bangalore", " BENGALURU " -> "Bengaluru"
    public static Optional<String> canonical(String city) {
        if (city == null) return Optional.empty();
        String key = city.trim().toLowerCase();
        if (ALIASES.containsKey(key)) return Optional.of(ALIASES.get(key));
        return CENTRES.keySet().stream().filter(c -> c.equalsIgnoreCase(key)).findFirst();
    }

    public static Point centre(String canonicalCity) {
        return CENTRES.get(canonicalCity);
    }

    public static Set<String> all() {
        return CENTRES.keySet();
    }
}
