package com.option.refit.domain.chatbot.gemini;

import org.springframework.boot.context.properties.ConfigurationProperties;

// Gemini API 설정. apiKey가 비어 있으면 Gemini를 호출하지 않고 규칙 기반 챗봇으로 폴백한다
@ConfigurationProperties(prefix = "gemini")
public record GeminiProperties(
        String apiKey,
        String baseUrl,
        String model,
        int maxOutputTokens,
        int maxToolRounds,
        int timeoutSeconds
) {

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }
}
