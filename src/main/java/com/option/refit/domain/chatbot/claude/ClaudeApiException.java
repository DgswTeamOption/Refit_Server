package com.option.refit.domain.chatbot.claude;

// Claude API 호출 실패(네트워크, 타임아웃, 4xx/5xx, 응답 형식 오류). 챗봇은 이 예외를 받으면 규칙 기반으로 폴백한다
public class ClaudeApiException extends RuntimeException {

    public ClaudeApiException(String message) {
        super(message);
    }

    public ClaudeApiException(String message, Throwable cause) {
        super(message, cause);
    }
}
