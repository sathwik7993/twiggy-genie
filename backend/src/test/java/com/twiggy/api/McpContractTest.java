package com.twiggy.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class McpContractTest extends McpTestSupport {

    static final List<String> REQUIRED_TOOLS = List.of("search_restaurants", "get_menu", "add_to_cart", "view_cart",
            "preview_order", "place_order", "track_order", "cancel_order");

    @Test
    void evalTokenEndpointMatchesContract() throws Exception {
        mvc.perform(post("/api/eval/token").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"diet\":\"eggetarian\",\"allergens\":[\"peanut\"],\"city\":\"Delhi\",\"budget\":500}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString());
    }

    @Test
    void evalUserGetsTheRequestedProfile() throws Exception {
        String token = evalToken("jain", "[\"gluten\"]", "Pune", 450);
        getAs(token, "/api/me")
                .andExpect(jsonPath("$.diet").value("jain"))
                .andExpect(jsonPath("$.allergens[0]").value("gluten"))
                .andExpect(jsonPath("$.city").value("Pune"))
                .andExpect(jsonPath("$.default_budget").value(450));
    }

    @Test
    void mcpRejectsMissingOrBadToken() throws Exception {
        rpc(null, "tools/list", "{}").andExpect(status().isUnauthorized());
        rpc("tg_wrong", "tools/list", "{}").andExpect(status().isUnauthorized());
    }

    @Test
    void initializeAndListExposesAllRequiredToolsWithSchemas() throws Exception {
        String token = evalToken("veg", "[]", "Bengaluru", null);
        rpc(token, "initialize", """
                {"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"test","version":"1"}}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.serverInfo.name").value("twiggy"));

        String list = rpc(token, "tools/list", "{}").andReturn().getResponse().getContentAsString();
        List<String> names = JsonPath.read(list, "$.result.tools[*].name");
        assertThat(names).containsAll(REQUIRED_TOOLS);
        for (String tool : REQUIRED_TOOLS) {
            List<Object> input = JsonPath.read(list, "$.result.tools[?(@.name == '" + tool + "')].inputSchema.type");
            List<Object> output = JsonPath.read(list, "$.result.tools[?(@.name == '" + tool + "')].outputSchema.type");
            assertThat(input).as(tool + " input schema").containsExactly("object");
            assertThat(output).as(tool + " output schema").containsExactly("object");
        }
    }

    @Test
    void getMenuR001ReturnsStructuredDishes() throws Exception {
        String token = evalToken("nonveg", "[]", "Bengaluru", null);
        String response = call(token, "get_menu", "{\"restaurant_id\":\"R001\"}");
        assertThat(isError(response)).isFalse();
        List<String> ids = field(response, ".restaurant.dishes[*].id");
        assertThat(ids).hasSize(25).contains("D0001");
    }
}
