package com.twiggy.api;

import com.jayway.jsonpath.JsonPath;
import com.twiggy.TestcontainersConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
abstract class ApiTestSupport {

    @Autowired
    protected MockMvc mvc;

    // creates a fresh user and returns their bearer token
    protected String signup(String diet, String allergensJson, String city) throws Exception {
        String email = "u" + UUID.randomUUID() + "@test.com";
        String body = """
                {"email":"%s","password":"secret-pass","name":"Test","diet":"%s","allergens":%s,"city":"%s"}
                """.formatted(email, diet, allergensJson, city);
        String response = mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.token");
    }

    protected ResultActions getAs(String token, String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", "Bearer " + token));
    }

    protected ResultActions postAs(String token, String url, String json) throws Exception {
        return mvc.perform(post(url).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    protected ResultActions addToCart(String token, String dishId, int quantity) throws Exception {
        return postAs(token, "/api/cart/items", """
                {"dish_id":"%s","quantity":%d}""".formatted(dishId, quantity));
    }
}
