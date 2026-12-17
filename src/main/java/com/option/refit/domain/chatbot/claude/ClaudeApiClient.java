package com.option.refit.domain.chatbot.claude;

import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.List;
import java.util.Map;

// Claude Messages API (POST /v1/messages) 호출 담당. 요청/응답은 API 스펙 그대로 Map으로 주고받는다
@Component
public class ClaudeApiClient {

    private final ClaudeProperties properties;
    private final RestClient restClient;

    public ClaudeApiClient(ClaudeProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(properties.timeoutSeconds()));
        this.restClient = RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    public boolean isAvailable() {
        return properties.isConfigured();
    }

    // system, messages, tools를 담아 한 번 호출하고 응답 본문(Map)을 그대로 돌려준다
    @SuppressWarnings("unchecked")
    public Map<String, Object> createMessage(String system, List<Map<String, Object>> messages,
                                             List<Map<String, Object>> tools) {
        if (!properties.isConfigured()) {
            throw new ClaudeApiException("CLAUDE_API_KEY가 설정되지 않았습니다");
        }

        Map<String, Object> body = Map.of(
                "model", properties.model(),
                "max_tokens", properties.maxTokens(),
                "system", system,
                "messages", messages,
                "tools", tools
        );

        try {
            Map<String, Object> response = restClient.post()
                    .uri("/v1/messages")
                    .header("x-api-key", properties.apiKey())
                    .header("anthropic-version", properties.anthropicVersion())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            if (response == null) {
                throw new ClaudeApiException("Claude API 응답이 비어 있습니다");
            }
            return response;
        } catch (RestClientException e) {
            // 오류 본문에 요청 정보가 섞일 수 있어 메시지에는 상태만 남긴다 (키는 어디에도 출력하지 않는다)
            throw new ClaudeApiException("Claude API 호출에 실패했습니다: " + e.getClass().getSimpleName(), e);
        }
    }
}
