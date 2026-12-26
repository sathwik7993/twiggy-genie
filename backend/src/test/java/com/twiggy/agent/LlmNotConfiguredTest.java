package com.twiggy.agent;

import com.twiggy.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

// the LLM_* lines copied from .env.example and left empty: the app must still start
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "LLM_BASE_URL=", "LLM_API_KEY=", "LLM_MODEL=", "LLM_PRICE_INPUT_PER_M=", "LLM_PRICE_OUTPUT_PER_M="})
@Import(TestcontainersConfiguration.class)
class LlmNotConfiguredTest extends AgentTestSupport {

    @Test
    void chatSaysWhatIsMissing() {
        String token = token();
        assertThat(get(token, "/api/chat/status").body()).contains("\"configured\":false");

        for (String path : new String[] {"/api/chat", "/api/chat/sync"}) {
            var response = post(token, path, "{\"message\":\"hi\"}");
            assertThat(response.statusCode()).isEqualTo(503);
            assertThat(response.body()).contains("LLM_NOT_CONFIGURED");
        }
    }
}
