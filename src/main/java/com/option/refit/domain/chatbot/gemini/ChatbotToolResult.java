package com.option.refit.domain.chatbot.gemini;

// tool 실행 결과. Gemini의 functionResponse(result 또는 error)로 전달된다
public record ChatbotToolResult(String content, boolean isError) {

    public static ChatbotToolResult ok(String content) {
        return new ChatbotToolResult(content, false);
    }

    public static ChatbotToolResult error(String content) {
        return new ChatbotToolResult(content, true);
    }
}
