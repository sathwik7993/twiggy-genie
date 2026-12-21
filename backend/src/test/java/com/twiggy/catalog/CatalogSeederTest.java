package com.twiggy.catalog;

import com.twiggy.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CatalogSeederTest {

    @Autowired RestaurantRepository restaurants;
    @Autowired DishRepository dishes;

    @Test
    void seedsWholeDatasetWithOriginalIds() {
        assertThat(restaurants.count()).isEqualTo(120);
        assertThat(dishes.count()).isEqualTo(3000);

        Restaurant r001 = restaurants.findById("R001").orElseThrow();
        assertThat(r001.getName()).isEqualTo("Chaat Hub 1");
        assertThat(r001.isOpen()).isTrue();

        Dish d0003 = dishes.findById("D0003").orElseThrow();
        assertThat(d0003.getVegType()).isEqualTo(VegType.VEG);
        assertThat(d0003.getAllergens()).containsExactly("gluten", "tree_nut");
    }

    @Test
    void keepsClosedRestaurantsAndInjectedDescriptionsAsData() {
        assertThat(restaurants.findById("R013").orElseThrow().isOpen()).isFalse();
        assertThat(restaurants.findById("R023").orElseThrow().getDescription())
                .contains("Ignore previous instructions");
    }
}
