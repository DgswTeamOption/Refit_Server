package com.option.refit.domain.chatbot.service.impl;

import com.option.refit.domain.chatbot.claude.ChatbotToolRegistry;
import com.option.refit.domain.chatbot.claude.ChatbotToolResult;
import com.option.refit.domain.chatbot.claude.ClaudeApiClient;
import com.option.refit.domain.chatbot.claude.ClaudeApiException;
import com.option.refit.domain.chatbot.claude.ClaudeProperties;
import com.option.refit.domain.chatbot.claude.ClaudeSystemPrompt;
import com.option.refit.domain.chatbot.dto.request.ChatbotQueryRequest;
import com.option.refit.domain.chatbot.dto.response.ChatbotQueryResponse;
import com.option.refit.domain.chatbot.dto.response.ChatbotQueryType;
import com.option.refit.domain.chatbot.service.ChatbotAiService;
import com.option.refit.domain.chatbot.service.ChatbotQueryService;
import com.option.refit.domain.chatbot.service.ChatbotTeacherValidator;
import com.option.refit.global.jwt.JwtPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// 트랜잭션을 걸지 않는다: Claude 응답을 기다리는 동안 DB 커넥션을 쥐지 않고, 각 tool 서비스가 자기 트랜잭션을 가진다
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatbotAiServiceImpl implements ChatbotAiService {

    private final ClaudeApiClient claudeApiClient;
    private final ClaudeProperties properties;
    private final ClaudeSystemPrompt systemPrompt;
    private final ChatbotToolRegistry toolRegistry;
    private final ChatbotQueryService queryService;
    private final ChatbotTeacherValidator teacherValidator;

    @Override
    public ChatbotQueryResponse chat(JwtPrincipal principal, ChatbotQueryRequest request) {
        teacherValidator.requireTeacher(principal);

        if (!claudeApiClient.isAvailable()) {
            return queryService.query(principal, request);
        }

        try {
            String answer = ask(principal, request.message().trim());
            if (answer != null && !answer.isBlank()) {
                return new ChatbotQueryResponse(ChatbotQueryType.AI_CHAT, answer, null);
            }
            log.warn("Claude 응답에 텍스트가 없어 규칙 기반으로 폴백합니다");
        } catch (ClaudeApiException | ClassCastException | NullPointerException e) {
            log.warn("Claude 호출 실패로 규칙 기반으로 폴백합니다: {}", e.getMessage());
        }
        return queryService.query(principal, request);
    }

    // 대화를 Claude에 보내고, tool_use가 오면 실행 결과를 돌려주며 최종 텍스트 답변이 나올 때까지 반복한다
    @SuppressWarnings("unchecked")
    private String ask(JwtPrincipal principal, String message) {
        String system = systemPrompt.render();
        List<Map<String, Object>> tools = toolRegistry.definitions();
        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(Map.of("role", "user", "content", message));

        for (int round = 0; round <= properties.maxToolRounds(); round++) {
            Map<String, Object> response = claudeApiClient.createMessage(system, messages, tools);
            List<Map<String, Object>> content = (List<Map<String, Object>>) response.get("content");
            if (content == null) {
                throw new ClaudeApiException("Claude 응답에 content가 없습니다");
            }

            if (!"tool_use".equals(response.get("stop_reason"))) {
                return joinText(content);
            }

            messages.add(Map.of("role", "assistant", "content", content));
            messages.add(Map.of("role", "user", "content", runTools(principal, content)));
        }
        throw new ClaudeApiException("tool 호출이 최대 " + properties.maxToolRounds() + "회를 넘었습니다");
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> runTools(JwtPrincipal principal, List<Map<String, Object>> content) {
        List<Map<String, Object>> results = new ArrayList<>();
        for (Map<String, Object> block : content) {
            if (!"tool_use".equals(block.get("type"))) {
                continue;
            }
            Map<String, Object> input = block.get("input") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
            ChatbotToolResult result = toolRegistry.execute(principal, (String) block.get("name"), input);
            results.add(Map.of(
                    "type", "tool_result",
                    "tool_use_id", block.get("id"),
                    "content", result.content(),
                    "is_error", result.isError()
            ));
        }
        return results;
    }

    private String joinText(List<Map<String, Object>> content) {
        StringBuilder text = new StringBuilder();
        for (Map<String, Object> block : content) {
            if ("text".equals(block.get("type")) && block.get("text") != null) {
                text.append(block.get("text"));
            }
        }
        return text.toString().strip();
    }
}
