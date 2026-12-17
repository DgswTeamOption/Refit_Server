package com.option.refit.domain.chatbot.claude;

import org.springframework.boot.context.properties.ConfigurationProperties;

// Claude Messages API 설정. apiKey가 비어 있으면 Claude를 호출하지 않고 규칙 기반 챗봇으로 폴백한다
@ConfigurationProperties(prefix = "claude")
public record ClaudeProperties(
        String apiKey,
        String baseUrl,
        String model,
        String anthropicVersion,
        int maxTokens,
        int maxToolRounds,
        int timeoutSeconds
) {

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }
}
