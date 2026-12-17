package com.option.refit.domain.chatbot.gemini;

import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Gemini generateContent API (POST /v1beta/models/{model}:generateContent) 호출 담당.
// 요청/응답은 API 스펙 그대로 Map으로 주고받는다
@Component
public class GeminiApiClient {

    private final GeminiProperties properties;
    private final RestClient restClient;

    public GeminiApiClient(GeminiProperties properties) {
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

    // systemInstruction, contents, tools(functionDeclarations)를 담아 한 번 호출하고 응답 본문(Map)을 그대로 돌려준다
    @SuppressWarnings("unchecked")
    public Map<String, Object> generateContent(String system, List<Map<String, Object>> contents,
                                               List<Map<String, Object>> functionDeclarations) {
        if (!properties.isConfigured()) {
            throw new GeminiApiException("GEMINI_API_KEY가 설정되지 않았습니다");
        }

        Map<String, Object> body = new HashMap<>();
        body.put("systemInstruction", Map.of("parts", List.of(Map.of("text", system))));
        body.put("contents", contents);
        body.put("generationConfig", Map.of("maxOutputTokens", properties.maxOutputTokens()));
        if (!functionDeclarations.isEmpty()) {
            body.put("tools", List.of(Map.of("functionDeclarations", functionDeclarations)));
        }

        try {
            Map<String, Object> response = restClient.post()
                    .uri("/v1beta/models/{model}:generateContent", properties.model())
                    .header("x-goog-api-key", properties.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            if (response == null) {
                throw new GeminiApiException("Gemini API 응답이 비어 있습니다");
            }
            return response;
        } catch (RestClientException e) {
            // 오류 본문에 요청 정보가 섞일 수 있어 메시지에는 종류만 남긴다 (키는 어디에도 출력하지 않는다)
            throw new GeminiApiException("Gemini API 호출에 실패했습니다: " + e.getClass().getSimpleName(), e);
        }
    }
}
