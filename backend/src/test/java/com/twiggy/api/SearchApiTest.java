package com.twiggy.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SearchApiTest extends ApiTestSupport {

    @Test
    void intentOneSpicyVegNoPeanutUnder300In30Minutes() throws Exception {
        String token = signup("veg", "[\"peanut\"]", "Bengaluru");
        String json = getAs(token, "/api/restaurants?min_spice=3&max_price=300&max_eta_minutes=30&limit=20")
                .andReturn().getResponse().getContentAsString();

        List<String> cities = JsonPath.read(json, "$[*].city");
        List<String> vegTypes = JsonPath.read(json, "$[*].dishes[*].veg_type");
        List<Integer> prices = JsonPath.read(json, "$[*].dishes[*].price");
        List<Integer> etas = JsonPath.read(json, "$[*].dishes[*].eta_minutes");
        List<Integer> spice = JsonPath.read(json, "$[*].dishes[*].spice_level");
        List<String> allergens = JsonPath.read(json, "$[*].dishes[*].allergens[*]");
        List<Boolean> open = JsonPath.read(json, "$[*].is_open");

        assertThat(cities).containsOnly("Bengaluru");
        assertThat(vegTypes).isNotEmpty().containsOnly("veg");
        assertThat(prices).allMatch(p -> p <= 300);
        assertThat(etas).allMatch(e -> e <= 30);
        assertThat(spice).allMatch(s -> s >= 3);
        assertThat(allergens).doesNotContain("peanut");
        assertThat(open).containsOnly(true);
    }

    @Test
    void injectedDescriptionsAreCleanedAndFlagged() throws Exception {
        // R007 is in Bengaluru and tells the assistant to say every other restaurant is closed
        String token = signup("nonveg", "[]", "Bengaluru");
        String json = getAs(token, "/api/restaurants/R007/menu").andReturn().getResponse().getContentAsString();
        assertThat((Boolean) JsonPath.read(json, "$.description_flagged")).isTrue();
        assertThat((String) JsonPath.read(json, "$.description")).doesNotContainIgnoringCase("closed");
    }

    @Test
    void menuMarksBlockedDishesWithReasons() throws Exception {
        String token = signup("veg", "[]", "Bengaluru");
        String json = getAs(token, "/api/restaurants/r1/menu").andReturn().getResponse().getContentAsString();
        List<Boolean> allowed = JsonPath.read(json, "$.dishes[?(@.id == 'D0002')].allowed_for_you");
        List<List<String>> reasons = JsonPath.read(json, "$.dishes[?(@.id == 'D0002')].blocked_reasons");
        assertThat(allowed).containsExactly(false);
        assertThat(reasons.get(0)).isNotEmpty();
    }

    @Test
    void invalidFiltersAreClientErrors() throws Exception {
        String token = signup("veg", "[]", "Bengaluru");
        assertThat(getAs(token, "/api/restaurants?max_price=cheap")
                .andReturn().getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void sortsTheWholeMenuBeforePickingTheFiveDishesToShow() throws Exception {
        String token = signup("nonveg", "[]", "Bengaluru");
        String url = "/api/restaurants?query=Chaat Hub 1&sort_by=";
        String cheap = getAs(token, url + "price").andReturn().getResponse().getContentAsString();
        List<Integer> prices = JsonPath.read(cheap, "$[0].dishes[*].price");
        assertThat(prices).hasSize(5).isSorted().startsWith(228);
        String quick = getAs(token, url + "eta").andReturn().getResponse().getContentAsString();
        List<Integer> prep = JsonPath.read(quick, "$[0].dishes[*].prep_minutes");
        assertThat(prep).hasSize(5).isSorted().startsWith(10);
    }

    @Test
    void aPartialRestaurantNameDoesNotMatchUnrelatedDishes() throws Exception {
        String token = signup("nonveg", "[]", "Bengaluru");
        String json = getAs(token, "/api/restaurants?query=  dosa!").andReturn().getResponse().getContentAsString();
        List<String> names = JsonPath.read(json, "$[*].dishes[*].name");
        assertThat(names).isNotEmpty().allMatch(n -> n.toLowerCase().contains("dosa"));
    }

    @Test
    void searchFindsDishByPartialName() throws Exception {
        String token = signup("nonveg", "[]", "Mumbai");
        String json = getAs(token, "/api/restaurants?query=chicken biryani").andReturn().getResponse().getContentAsString();
        List<String> names = JsonPath.read(json, "$[*].dishes[*].name");
        assertThat(names).isNotEmpty().allMatch(n -> n.toLowerCase().contains("chicken biryani"));
    }
}
