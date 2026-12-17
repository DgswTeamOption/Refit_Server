package com.option.refit.domain.chatbot.claude;

// tool 실행 결과. Claude의 tool_result 블록(content, is_error)으로 그대로 전달된다
public record ChatbotToolResult(String content, boolean isError) {

    public static ChatbotToolResult ok(String content) {
        return new ChatbotToolResult(content, false);
    }

    public static ChatbotToolResult error(String content) {
        return new ChatbotToolResult(content, true);
    }
}
