package com.twiggy.agent;

import org.springframework.boot.context.properties.ConfigurationProperties;

// twiggy.genie.* in application.properties; prices are USD per million tokens, only for the cost shown
@ConfigurationProperties("twiggy.genie")
record GenieProperties(String mcpUrl, String apiKey, String model, Double priceInputPerM, Double priceOutputPerM) {

    boolean llmConfigured() {
        return apiKey != null && !apiKey.isBlank() && model != null && !model.isBlank();
    }

    double costUsd(AgentEvent.Usage usage) {
        double dollars = usage.inputTokens() * orZero(priceInputPerM) + usage.outputTokens() * orZero(priceOutputPerM);
        return dollars / 1_000_000;
    }

    private static double orZero(Double price) {
        return price == null ? 0 : price;
    }
}
