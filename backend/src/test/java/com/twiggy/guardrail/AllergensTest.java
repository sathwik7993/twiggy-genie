package com.twiggy.guardrail;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AllergensTest {

    @Test
    void mapsCommonWordsToDatasetTags() {
        assertThat(Allergens.normalise(List.of("Peanuts", "milk", "Tree nuts", "prawn", "Soya", "eggs", "wheat")))
                .containsExactly("peanut", "dairy", "tree_nut", "shellfish", "soy", "egg", "gluten");
    }

    @Test
    void plainNutsBlocksBothKinds() {
        assertThat(Allergens.normalise(List.of("nuts"))).containsExactlyInAnyOrder("peanut", "tree_nut");
    }

    @Test
    void keepsUnknownAndDropsBlanks() {
        assertThat(Allergens.normalise(List.of("Sesame", " ", "peanut", "PEANUT"))).containsExactly("sesame", "peanut");
        assertThat(Allergens.normalise(null)).isEmpty();
    }
}
