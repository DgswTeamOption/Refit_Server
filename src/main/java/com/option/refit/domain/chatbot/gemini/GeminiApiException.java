package com.option.refit.domain.chatbot.gemini;

// Gemini API 호출 실패(네트워크, 타임아웃, 4xx/5xx, 응답 형식 오류). 챗봇은 이 예외를 받으면 규칙 기반으로 폴백한다
public class GeminiApiException extends RuntimeException {

    public GeminiApiException(String message) {
        super(message);
    }

    public GeminiApiException(String message, Throwable cause) {
        super(message, cause);
    }
}
