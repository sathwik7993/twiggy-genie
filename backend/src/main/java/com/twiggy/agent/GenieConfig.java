package com.twiggy.agent;

import org.springframework.ai.openai.http.okhttp.OpenAiHttpClientBuilderCustomizer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableConfigurationProperties(GenieProperties.class)
class GenieConfig {

    @Bean
    OpenAiHttpClientBuilderCustomizer geminiCompatibility(ObjectMapper json) {
        return client -> client.interceptor(new GeminiThoughtSignature(json));
    }
}
