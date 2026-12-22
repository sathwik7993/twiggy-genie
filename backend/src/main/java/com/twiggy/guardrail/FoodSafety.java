package com.twiggy.guardrail;

import com.twiggy.catalog.Dish;
import com.twiggy.catalog.VegType;
import com.twiggy.common.ApiException;
import com.twiggy.user.Diet;
import com.twiggy.user.User;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// The single place that decides if a user may eat a dish. Search, menu, cart and
// order placement all call this, so no entry point (REST, MCP, Genie) can skip it.
@Component
public class FoodSafety {

    public List<Violation> check(User user, Dish dish) {
        List<Violation> violations = new ArrayList<>();
        if (!dietAllows(user.getDiet(), dish)) {
            violations.add(new Violation(Violation.Type.DIET,
                    dish.getName() + " is " + describe(dish) + ", not suitable for a " + user.getDiet().code() + " diet"));
        }
        for (String allergen : user.getAllergens()) {
            if (containsAllergen(dish, allergen)) {
                violations.add(new Violation(Violation.Type.ALLERGEN,
                        dish.getName() + " contains " + allergen));
            }
        }
        return violations;
    }

    public boolean isSafe(User user, Dish dish) {
        return check(user, dish).isEmpty();
    }

    public void requireSafe(User user, Dish dish) {
        List<Violation> violations = check(user, dish);
        if (violations.isEmpty()) return;
        List<String> reasons = violations.stream().map(Violation::detail).toList();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("dish_id", dish.getId());
        details.put("reasons", reasons);
        throw ApiException.rejected(violations.get(0).code(), "Blocked: " + String.join("; ", reasons), details);
    }

    static boolean dietAllows(Diet diet, Dish dish) {
        return switch (diet) {
            case NONVEG -> true;
            case EGGETARIAN -> dish.getVegType() != VegType.NONVEG;
            case VEG -> dish.getVegType() == VegType.VEG;
            case JAIN -> dish.getVegType() == VegType.VEG && dish.isJainFriendly();
        };
    }

    static boolean containsAllergen(Dish dish, String allergen) {
        if (dish.getAllergens().contains(allergen)) return true;
        // for allergens the dataset does not tag (sesame, mustard...), fall back to the dish name
        if (!Allergens.KNOWN.contains(allergen)) {
            return dish.getName().toLowerCase().contains(allergen.replace('_', ' '));
        }
        return false;
    }

    private static String describe(Dish dish) {
        if (dish.getVegType() == VegType.VEG && !dish.isJainFriendly()) return "not jain friendly";
        return dish.getVegType() == VegType.NONVEG ? "non-veg" : dish.getVegType() == VegType.EGG ? "contains egg" : "veg";
    }
}
