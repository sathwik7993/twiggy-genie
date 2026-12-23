package com.twiggy.agent;

import com.jayway.jsonpath.JsonPath;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class GeminiThoughtSignatureTest {

    @Test
    void addsThePlaceholderToEveryToolCallAndNothingElse() {
        String request = """
                {"model":"m","messages":[{"role":"user","content":"hi ₹"},
                 {"role":"assistant","tool_calls":[{"id":"1","type":"function","function":{"name":"view_cart","arguments":"{}"}}]},
                 {"role":"tool","tool_call_id":"1","content":"{}"}]}""";

        String patched = new String(new GeminiThoughtSignature(new JsonMapper())
                .addSignatures(request.getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8);

        assertThat((String) JsonPath.read(patched, "$.messages[1].tool_calls[0].extra_content.google.thought_signature"))
                .isEqualTo(GeminiThoughtSignature.SKIP);
        assertThat((String) JsonPath.read(patched, "$.messages[0].content")).isEqualTo("hi ₹");
        assertThat((String) JsonPath.read(patched, "$.messages[2].content")).isEqualTo("{}");
    }

    @Test
    void rewritesOnlyRequestsToGemini() throws IOException {
        assertThat(sentTo("https://generativelanguage.googleapis.com/v1beta/openai/chat/completions"))
                .contains(GeminiThoughtSignature.SKIP);
        assertThat(sentTo("https://api.groq.com/openai/v1/chat/completions"))
                .doesNotContain(GeminiThoughtSignature.SKIP);
    }

    // runs the interceptor inside OkHttp; a second one answers, so nothing leaves the machine
    private static String sentTo(String url) throws IOException {
        Buffer sent = new Buffer();
        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(new GeminiThoughtSignature(new JsonMapper()))
                .addInterceptor(chain -> {
                    chain.request().body().writeTo(sent);
                    return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                            .code(200).message("OK").body(ResponseBody.create("", null)).build();
                })
                .build();
        String body = "{\"messages\":[{\"role\":\"assistant\",\"tool_calls\":[{\"id\":\"1\"}]}]}";
        var request = new Request.Builder().url(url)
                .post(RequestBody.create(body, MediaType.get("application/json"))).build();
        client.newCall(request).execute().close();
        return sent.readUtf8();
    }
}
