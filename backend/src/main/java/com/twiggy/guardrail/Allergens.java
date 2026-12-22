package com.twiggy.guardrail;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Turns whatever the user typed ("Peanuts", "milk", "prawns") into the dataset's
// allergen tags. When unsure we map to more tags, never fewer: over-blocking is safe,
// under-blocking can hurt someone.
public final class Allergens {

    public static final Set<String> KNOWN = Set.of(
            "dairy", "gluten", "soy", "peanut", "tree_nut", "egg", "shellfish");

    private static final Map<String, List<String>> ALIASES = Map.ofEntries(
            Map.entry("milk", List.of("dairy")),
            Map.entry("lactose", List.of("dairy")),
            Map.entry("cheese", List.of("dairy")),
            Map.entry("paneer", List.of("dairy")),
            Map.entry("ghee", List.of("dairy")),
            Map.entry("wheat", List.of("gluten")),
            Map.entry("maida", List.of("gluten")),
            Map.entry("soya", List.of("soy")),
            Map.entry("soybean", List.of("soy")),
            Map.entry("groundnut", List.of("peanut")),
            Map.entry("nut", List.of("peanut", "tree_nut")),
            Map.entry("treenut", List.of("tree_nut")),
            Map.entry("cashew", List.of("tree_nut")),
            Map.entry("almond", List.of("tree_nut")),
            Map.entry("walnut", List.of("tree_nut")),
            Map.entry("pistachio", List.of("tree_nut")),
            Map.entry("eggs", List.of("egg")),
            Map.entry("prawn", List.of("shellfish")),
            Map.entry("shrimp", List.of("shellfish")),
            Map.entry("crab", List.of("shellfish")),
            Map.entry("lobster", List.of("shellfish")));

    private Allergens() {}

    public static List<String> normalise(List<String> raw) {
        if (raw == null) return List.of();
        Set<String> out = new LinkedHashSet<>();
        for (String item : raw) {
            if (item == null || item.isBlank()) continue;
            out.addAll(normaliseOne(item));
        }
        return new ArrayList<>(out);
    }

    static List<String> normaliseOne(String item) {
        String key = item.trim().toLowerCase().replace('-', '_').replace(' ', '_');
        if (KNOWN.contains(key)) return List.of(key);
        String singular = key.endsWith("s") ? key.substring(0, key.length() - 1) : key;
        if (KNOWN.contains(singular)) return List.of(singular);
        String compact = singular.replace("_", "");
        if (ALIASES.containsKey(compact)) return ALIASES.get(compact);
        if (ALIASES.containsKey(key)) return ALIASES.get(key);
        // unknown allergen (e.g. "sesame"): keep it, FoodSafety also checks dish names for it
        return List.of(key);
    }
}
