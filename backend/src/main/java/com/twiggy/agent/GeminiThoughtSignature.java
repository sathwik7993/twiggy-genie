package com.twiggy.agent;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okio.Buffer;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;

// Gemini 3 returns a "thought signature" with every tool call and rejects the next request unless
// it comes back. Spring AI's OpenAI client drops that non-standard field, so for Gemini only we
// send Google's documented placeholder that skips the check. Other providers are not touched.
class GeminiThoughtSignature implements Interceptor {

    static final String SKIP = "skip_thought_signature_validator";
    private static final String HOST = "generativelanguage.googleapis.com";

    private final ObjectMapper json;

    GeminiThoughtSignature(ObjectMapper json) {
        this.json = json;
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request request = chain.request();
        RequestBody body = request.body();
        if (body == null || !request.url().host().equals(HOST)) return chain.proceed(request);

        Buffer buffer = new Buffer();
        body.writeTo(buffer);
        RequestBody patched = RequestBody.create(addSignatures(buffer.readByteArray()), body.contentType());
        return chain.proceed(request.newBuilder().method(request.method(), patched).build());
    }

    byte[] addSignatures(byte[] chatRequest) {
        var root = json.readTree(chatRequest);
        for (var message : root.path("messages")) {
            for (var call : message.path("tool_calls")) {
                if (call instanceof ObjectNode toolCall && !toolCall.has("extra_content")) {
                    toolCall.putObject("extra_content").putObject("google").put("thought_signature", SKIP);
                }
            }
        }
        return json.writeValueAsBytes(root);
    }
}
