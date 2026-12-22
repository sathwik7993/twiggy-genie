package com.twiggy.guardrail;

import com.twiggy.catalog.Dish;
import com.twiggy.catalog.VegType;
import com.twiggy.user.Diet;
import com.twiggy.user.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FoodSafetyTest {

    private final FoodSafety safety = new FoodSafety();

    static Dish dish(VegType type, boolean jain, String... allergens) {
        return new Dish("D9999", "R001", "Test Dish", type, jain, 2, List.of(allergens), 200, 15, 4.0);
    }

    static User user(Diet diet, String... allergens) {
        User u = new User("t@t.com", null, "T");
        u.updateProfile(diet, Allergens.normalise(List.of(allergens)), "Bengaluru", "x", 12.97, 77.59, null);
        return u;
    }

    // diet,       veg_type, jain_friendly, allowed
    @ParameterizedTest
    @CsvSource({
            "VEG,        VEG,    false, true",
            "VEG,        EGG,    false, false",
            "VEG,        NONVEG, false, false",
            "EGGETARIAN, VEG,    false, true",
            "EGGETARIAN, EGG,    false, true",
            "EGGETARIAN, NONVEG, false, false",
            "JAIN,       VEG,    true,  true",
            "JAIN,       VEG,    false, false",
            "JAIN,       EGG,    false, false",
            "NONVEG,     NONVEG, false, true",
            "NONVEG,     EGG,    false, true",
    })
    void dietMatrix(Diet diet, VegType type, boolean jain, boolean allowed) {
        assertThat(safety.isSafe(user(diet), dish(type, jain))).isEqualTo(allowed);
    }

    @Test
    void blocksTaggedAllergen() {
        var violations = safety.check(user(Diet.NONVEG, "peanut"), dish(VegType.VEG, false, "peanut", "dairy"));
        assertThat(violations).extracting(Violation::type).containsExactly(Violation.Type.ALLERGEN);
    }

    @Test
    void aliasesStillBlock() {
        // user typed "Peanuts" and "prawns", the dataset says peanut and shellfish
        User u = user(Diet.NONVEG, "Peanuts", "prawns");
        assertThat(safety.isSafe(u, dish(VegType.NONVEG, false, "shellfish"))).isFalse();
        assertThat(safety.isSafe(u, dish(VegType.VEG, false, "peanut"))).isFalse();
    }

    @Test
    void unknownAllergenFallsBackToDishName() {
        User u = user(Diet.NONVEG, "sesame");
        Dish sesame = new Dish("D9998", "R001", "Sesame Noodles", VegType.VEG, false, 2, List.of(), 200, 15, 4.0);
        assertThat(safety.isSafe(u, sesame)).isFalse();
    }

    @Test
    void reportsBothDietAndAllergen() {
        var violations = safety.check(user(Diet.VEG, "egg"), dish(VegType.EGG, false, "egg"));
        assertThat(violations).hasSize(2);
    }
}
