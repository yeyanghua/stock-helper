package com.das.stockhelper.llm.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
@ConditionalOnProperty(name = "llm.provider", havingValue = "claude", matchIfMissing = true)
public class ClaudeClient implements LlmClient {

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    public ClaudeClient(
            @Value("${llm.claude.api-key:}") String apiKey,
            @Value("${llm.claude.model:claude-sonnet-4-20250514}") String model,
            @Value("${llm.claude.base-url:https://api.anthropic.com}") String baseUrl
    ) {
        this.apiKey = apiKey;
        this.model = model;
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("x-api-key", apiKey)
                .defaultHeader("anthropic-version", "2023-06-01")
                .defaultHeader("content-type", "application/json")
                .build();
    }

    @Override
    public String chat(String prompt) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("Claude API key not configured, returning fallback");
            return "LLM未配置，请设置 llm.claude.api-key";
        }

        try {
            Map<String, Object> requestBody = Map.of(
                    "model", model,
                    "max_tokens", 1024,
                    "messages", List.of(Map.of("role", "user", "content", prompt))
            );

            @SuppressWarnings("unchecked")
            Map<String, Object> response = restClient.post()
                    .uri("/v1/messages")
                    .body(requestBody)
                    .retrieve()
                    .body(Map.class);

            if (response != null && response.containsKey("content")) {
                @SuppressWarnings("unchecked")
                var content = (List<Map<String, String>>) response.get("content");
                if (!content.isEmpty()) {
                    return content.get(0).get("text");
                }
            }
            return "LLM返回空结果";
        } catch (Exception e) {
            log.error("Claude API调用失败", e);
            return "LLM调用失败: " + e.getMessage();
        }
    }

    @Override
    public String getName() {
        return "claude";
    }
}
