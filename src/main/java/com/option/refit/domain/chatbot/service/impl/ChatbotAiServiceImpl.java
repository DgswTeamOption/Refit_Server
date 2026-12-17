package com.option.refit.domain.chatbot.service.impl;

import com.option.refit.domain.chatbot.gemini.ChatbotToolRegistry;
import com.option.refit.domain.chatbot.gemini.ChatbotToolResult;
import com.option.refit.domain.chatbot.gemini.GeminiApiClient;
import com.option.refit.domain.chatbot.gemini.GeminiApiException;
import com.option.refit.domain.chatbot.gemini.GeminiProperties;
import com.option.refit.domain.chatbot.gemini.GeminiSystemPrompt;
import com.option.refit.domain.chatbot.dto.request.ChatbotQueryRequest;
import com.option.refit.domain.chatbot.dto.response.ChatbotQueryResponse;
import com.option.refit.domain.chatbot.dto.response.ChatbotQueryType;
import com.option.refit.domain.chatbot.service.ChatbotAiService;
import com.option.refit.domain.chatbot.service.ChatbotQueryService;
import com.option.refit.domain.chatbot.service.ChatbotTeacherValidator;
import com.option.refit.domain.user.repository.UserRepository;
import com.option.refit.global.jwt.JwtPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// 트랜잭션을 걸지 않는다: Gemini 응답을 기다리는 동안 DB 커넥션을 쥐지 않고, 각 tool 서비스가 자기 트랜잭션을 가진다
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatbotAiServiceImpl implements ChatbotAiService {

    private final GeminiApiClient geminiApiClient;
    private final GeminiProperties properties;
    private final GeminiSystemPrompt systemPrompt;
    private final ChatbotToolRegistry toolRegistry;
    private final ChatbotQueryService queryService;
    private final ChatbotTeacherValidator teacherValidator;
    private final UserRepository userRepository;

    @Override
    public ChatbotQueryResponse chat(JwtPrincipal principal, ChatbotQueryRequest request) {
        teacherValidator.requireTeacher(principal);

        if (!geminiApiClient.isAvailable()) {
            return queryService.query(principal, request);
        }

        try {
            String answer = ask(principal, request.message().trim());
            if (answer != null && !answer.isBlank()) {
                return new ChatbotQueryResponse(ChatbotQueryType.AI_CHAT, answer, null);
            }
            log.warn("Gemini 응답에 텍스트가 없어 규칙 기반으로 폴백합니다");
        } catch (GeminiApiException | ClassCastException | NullPointerException e) {
            log.warn("Gemini 호출 실패로 규칙 기반으로 폴백합니다: {}", e.getMessage());
        }
        return queryService.query(principal, request);
    }

    // 대화를 Gemini에 보내고, functionCall이 오면 실행 결과를 돌려주며 최종 텍스트 답변이 나올 때까지 반복한다
    @SuppressWarnings("unchecked")
    private String ask(JwtPrincipal principal, String message) {
        String system = renderSystemPrompt(principal);
        List<Map<String, Object>> declarations = toolRegistry.definitions();
        List<Map<String, Object>> contents = new ArrayList<>();
        contents.add(Map.of("role", "user", "parts", List.of(Map.of("text", message))));

        for (int round = 0; round <= properties.maxToolRounds(); round++) {
            Map<String, Object> response = geminiApiClient.generateContent(system, contents, declarations);
            Map<String, Object> content = firstCandidateContent(response);
            List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");
            if (parts == null) {
                throw new GeminiApiException("Gemini 응답에 parts가 없습니다");
            }

            List<Map<String, Object>> calls = parts.stream().filter(p -> p.get("functionCall") != null).toList();
            if (calls.isEmpty()) {
                return joinText(parts);
            }

            // 모델이 보낸 content를 그대로 되돌려 보내야 한다 (thought signature 등이 parts에 들어 있다)
            contents.add(Map.of("role", "model", "parts", parts));
            contents.add(Map.of("role", "user", "parts", runTools(principal, calls)));
        }
        throw new GeminiApiException("tool 호출이 최대 " + properties.maxToolRounds() + "회를 넘었습니다");
    }

    // 로그인한 사용자의 이름·역할만 프롬프트에 넣는다. 못 찾거나 조회에 실패하면 이름 없이 기존처럼 동작한다
    private String renderSystemPrompt(JwtPrincipal principal) {
        try {
            return userRepository.findByIdAndDeletedAtIsNull(principal.userId())
                    .map(user -> systemPrompt.render(user.getName(), user.getRole()))
                    .orElseGet(systemPrompt::render);
        } catch (RuntimeException e) {
            log.warn("사용자 정보를 조회하지 못해 이름 없이 진행합니다: userId={}", principal.userId());
            return systemPrompt.render();
        }
    }

    // 안전 필터 등으로 candidates가 비면 예외 -> 폴백
    @SuppressWarnings("unchecked")
    private Map<String, Object> firstCandidateContent(Map<String, Object> response) {
        List<Map<String, Object>> candidates = (List<Map<String, Object>>) response.get("candidates");
        if (candidates == null || candidates.isEmpty() || candidates.get(0).get("content") == null) {
            throw new GeminiApiException("Gemini 응답에 candidates가 없습니다");
        }
        return (Map<String, Object>) candidates.get(0).get("content");
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> runTools(JwtPrincipal principal, List<Map<String, Object>> calls) {
        List<Map<String, Object>> results = new ArrayList<>();
        for (Map<String, Object> call : calls) {
            Map<String, Object> functionCall = (Map<String, Object>) call.get("functionCall");
            String name = (String) functionCall.get("name");
            Map<String, Object> args = functionCall.get("args") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();

            ChatbotToolResult result = toolRegistry.execute(principal, name, args);

            Map<String, Object> functionResponse = new HashMap<>();
            functionResponse.put("name", name);
            functionResponse.put("response", Map.of(result.isError() ? "error" : "result", result.content()));
            if (functionCall.get("id") != null) {
                functionResponse.put("id", functionCall.get("id"));
            }
            results.add(Map.of("functionResponse", functionResponse));
        }
        return results;
    }

    private String joinText(List<Map<String, Object>> parts) {
        StringBuilder text = new StringBuilder();
        for (Map<String, Object> part : parts) {
            // thought(생각 요약) 파트는 답변에 섞지 않는다
            if (part.get("text") != null && !Boolean.TRUE.equals(part.get("thought"))) {
                text.append(part.get("text"));
            }
        }
        return text.toString().strip();
    }
}
