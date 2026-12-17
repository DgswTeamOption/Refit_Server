package com.option.refit.domain.chatbot.service;

import com.option.refit.domain.chatbot.dto.request.ChatbotQueryRequest;
import com.option.refit.domain.chatbot.dto.response.ChatbotQueryResponse;
import com.option.refit.global.jwt.JwtPrincipal;

public interface ChatbotAiService {

    // Claude가 tool로 실제 데이터를 조회해 답한다. 키가 없거나 호출이 실패하면 규칙 기반(ChatbotQueryService)으로 폴백
    ChatbotQueryResponse chat(JwtPrincipal principal, ChatbotQueryRequest request);
}
