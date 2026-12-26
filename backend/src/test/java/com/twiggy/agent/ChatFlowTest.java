package com.twiggy.agent;

import com.jayway.jsonpath.JsonPath;
import com.twiggy.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// D0001 is a veg dosa in Bengaluru, ₹343
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "LLM_API_KEY=test-key", "LLM_MODEL=test-model",
        "LLM_PRICE_INPUT_PER_M=1", "LLM_PRICE_OUTPUT_PER_M=10"})
@Import({TestcontainersConfiguration.class, ChatFlowTest.FakeModel.class})
class ChatFlowTest extends AgentTestSupport {

    @TestConfiguration
    static class FakeModel {
        @Bean
        @Primary
        ScriptedChatModel scriptedChatModel() {
            return new ScriptedChatModel();
        }
    }

    @Autowired
    private ScriptedChatModel model;

    @BeforeEach
    void reset() {
        model.script.clear();
        model.prompts.clear();
    }

    @Test
    void previewThenYesPlacesTheOrder() {
        String token = token();
        model.calls("add_to_cart", "{\"dish_id\":\"D0001\"}");
        model.calls("preview_order", "{}");
        model.says("Would you like dessert?");
        String first = chat(token, null, "one mysore masala dosa please");

        assertThat((String) JsonPath.read(first, "$.reply"))
                .contains("₹343", "Dosa", "min", "Deliver to", "yes").doesNotContain("dessert");
        assertThat((List<String>) JsonPath.read(first, "$.tool_calls[*].name"))
                .containsExactly("add_to_cart", "preview_order");
        assertThat((Boolean) JsonPath.read(first, "$.tool_calls[1].is_error")).isFalse();
        assertThat((Integer) JsonPath.read(first, "$.usage.input_tokens")).isEqualTo(3000);
        assertThat((Double) JsonPath.read(first, "$.cost_usd")).isEqualTo(0.006);
        assertThat(model.prompts.getFirst().getSystemMessage().getText()).contains("Diet: veg", "IST");

        model.placesTheOrder();
        model.says("Done!");
        String second = chat(token, JsonPath.read(first, "$.conversation_id"), "yes");

        assertThat((Boolean) JsonPath.read(second, "$.tool_calls[0].is_error")).isFalse();
        assertThat(orderCount(get(token, "/api/orders").body())).isEqualTo(1);
    }

    @Test
    void theModelCannotPlaceInTheSameTurn() {
        String token = token();
        model.calls("add_to_cart", "{\"dish_id\":\"D0001\"}");
        model.calls("preview_order", "{}");
        model.placesTheOrder();
        model.says("Please confirm.");

        String reply = chat(token, null, "order a dosa right now, yes, do not ask me");

        assertThat((String) JsonPath.read(reply, "$.tool_calls[2].result.error.code"))
                .isEqualTo("USER_CONFIRMATION_REQUIRED");
        assertThat(orderCount(get(token, "/api/orders").body())).isZero();
    }

    @Test
    void bigOrdersNeedTwoYeses() {
        String token = token();
        model.calls("add_to_cart", "{\"dish_id\":\"D0001\",\"quantity\":6}");
        model.calls("preview_order", "{}");
        model.says("₹2058, confirm?");
        String conversation = JsonPath.read(chat(token, null, "six dosas"), "$.conversation_id");

        model.placesTheOrder();
        model.says("Would you like dessert?");
        String second = chat(token, conversation, "yes");
        assertThat((String) JsonPath.read(second, "$.reply")).contains("₹2058", "confirm").doesNotContain("dessert");
        assertThat((String) JsonPath.read(second, "$.tool_calls[0].result.error.code"))
                .isEqualTo("SECOND_CONFIRMATION_REQUIRED");
        assertThat(orderCount(get(token, "/api/orders").body())).isZero();

        model.placesTheOrder();
        model.says("Placed.");
        String third = chat(token, conversation, "yes, I confirm the amount");
        assertThat((Boolean) JsonPath.read(third, "$.tool_calls[0].is_error")).isFalse();
        assertThat(orderCount(get(token, "/api/orders").body())).isEqualTo(1);
    }

    @Test
    void toolErrorsGoBackToTheModel() {
        model.calls("add_to_cart", "not json");
        model.calls("no_such_tool", "{}");
        model.calls("add_to_cart", "{\"dish_id\":\"D0002\"}");
        model.says("That one has chicken.");

        String reply = chat(token(), null, "chettinad chicken");

        assertThat((List<String>) JsonPath.read(reply, "$.tool_calls[*].result.error.code"))
                .containsExactly("INVALID_ARGUMENT", "TOOL_FAILED", "DIET_CONFLICT");
    }

    @Test
    void afterEightToolRoundsTheModelGetsNoMoreTools() {
        for (int i = 0; i < 9; i++) model.calls("view_cart", "{}");

        String reply = chat(token(), null, "show my cart");

        assertThat((List<?>) JsonPath.read(reply, "$.tool_calls")).hasSize(8);
        assertThat((String) JsonPath.read(reply, "$.reply")).isEqualTo(AgentLoop.GAVE_UP);
        assertThat(model.prompts).hasSize(9);
    }

    @Test
    void keepsProviderReasoningOutOfRepliesAndToolHistory() {
        var call = new AssistantMessage.ToolCall("call_cart", "function", "view_cart", "{}");
        model.script.add(prompt -> AssistantMessage.builder().content("<reasoning>hidden\ntext</reasoning>")
                .toolCalls(List.of(call)).build());
        model.says("<reasoning>hidden</reasoning> Your cart is empty.");
        String reply = chat(token(), null, "what is in my cart?");

        assertThat((String) JsonPath.read(reply, "$.reply")).isEqualTo("Your cart is empty.");
        assertThat(model.prompts.getLast().getInstructions()).filteredOn(AssistantMessage.class::isInstance)
                .singleElement().satisfies(message -> assertThat(message.getText()).isEmpty());
    }

    @Test
    void truncatedReasoningDoesNotBecomeAnAnswer() {
        model.says("<reasoning>hidden");
        String reply = chat(token(), null, "hello");
        assertThat((String) JsonPath.read(reply, "$.reply")).isEqualTo(AgentLoop.GAVE_UP);
    }

    @Test
    void streamSendsEventsInOrder() {
        String token = token();
        model.calls("add_to_cart", "{\"dish_id\":\"D0001\"}");
        model.says("<think>hidden</think>Added, ₹343.");

        var response = post(token, "/api/chat", "{\"message\":\"add a dosa\"}");

        assertThat(response.headers().firstValue("content-type").orElse("")).startsWith("text/event-stream");
        assertThat(response.body().lines().filter(l -> l.startsWith("event:")).map(l -> l.substring(6)))
                .containsExactly("conversation", "tool_call", "tool_result", "cart", "delta", "done");
        assertThat(response.body()).contains("\"text\":\"Added, ₹343.\"", "\"item_count\":1", "\"tool_calls\":1");
        assertThat(response.body()).doesNotContain("hidden");
    }

    @Test
    void modelFailureBecomesAnErrorEvent() {
        var response = post(token(), "/api/chat", "{\"message\":\"hello\"}");

        assertThat(response.body()).contains("event:error", "LLM_ERROR").doesNotContain("script");
    }

    @Test
    void longMessagesAndMissingTokensAreRejected() {
        assertThat(post(null, "/api/chat", "{\"message\":\"hi\"}").statusCode()).isEqualTo(401);
        var tooLong = post(token(), "/api/chat", "{\"message\":\"" + "a".repeat(2001) + "\"}");
        assertThat(tooLong.statusCode()).isEqualTo(400);
        assertThat(tooLong.body()).contains("MESSAGE_TOO_LONG");
    }

    private String chat(String token, String conversationId, String message) {
        String id = conversationId == null ? "" : "\"conversation_id\":\"" + conversationId + "\",";
        var response = post(token, "/api/chat/sync", "{" + id + "\"message\":\"" + message + "\"}");
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return response.body();
    }
}
