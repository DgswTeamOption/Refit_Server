package com.option.refit.domain.chatbot.service;

import com.option.refit.domain.chatbot.claude.ChatbotToolRegistry;
import com.option.refit.domain.chatbot.claude.ChatbotToolResult;
import com.option.refit.domain.chatbot.claude.ClaudeApiClient;
import com.option.refit.domain.chatbot.claude.ClaudeApiException;
import com.option.refit.domain.chatbot.claude.ClaudeProperties;
import com.option.refit.domain.chatbot.claude.ClaudeSystemPrompt;
import com.option.refit.domain.chatbot.dto.request.ChatbotQueryRequest;
import com.option.refit.domain.chatbot.dto.response.ChatbotQueryResponse;
import com.option.refit.domain.chatbot.dto.response.ChatbotQueryType;
import com.option.refit.domain.chatbot.service.impl.ChatbotAiServiceImpl;
import com.option.refit.domain.user.entity.Role;
import com.option.refit.global.error.securityError.exception.RoleAccessDeniedException;
import com.option.refit.global.jwt.JwtPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatbotAiServiceTest {

    private final JwtPrincipal teacher = new JwtPrincipal(1L, Role.TEACHER);
    private final ChatbotQueryRequest request = new ChatbotQueryRequest("김민수 현황 알려줘", null);
    private final ChatbotQueryResponse fallback = new ChatbotQueryResponse(ChatbotQueryType.GUIDE, "폴백", null);

    @Mock ClaudeApiClient claudeApiClient;
    @Mock ChatbotToolRegistry toolRegistry;
    @Mock ChatbotQueryService queryService;

    private ChatbotAiServiceImpl service;

    @BeforeEach
    void setUp() {
        ClaudeProperties properties = new ClaudeProperties("key", "http://x", "claude-haiku-5-5", "2026-10-21", 1024, 2, 5);
        service = new ChatbotAiServiceImpl(claudeApiClient, properties, new ClaudeSystemPrompt(),
                toolRegistry, queryService, new ChatbotTeacherValidator());
    }

    private Map<String, Object> textResponse(String text) {
        return Map.of("stop_reason", "end_turn", "content", List.of(Map.of("type", "text", "text", text)));
    }

    private Map<String, Object> toolUseResponse(String toolName, Map<String, Object> input) {
        return Map.of("stop_reason", "tool_use", "content", List.of(
                Map.of("type", "text", "text", "조회할게요"),
                Map.of("type", "tool_use", "id", "toolu_1", "name", toolName, "input", input)));
    }

    @Test
    void returnsClaudeTextWithoutTools() {
        when(claudeApiClient.isAvailable()).thenReturn(true);
        when(toolRegistry.definitions()).thenReturn(List.of());
        when(claudeApiClient.createMessage(any(), any(), any())).thenReturn(textResponse("안녕하세요 선생님!"));

        ChatbotQueryResponse response = service.chat(teacher, request);

        assertThat(response.type()).isEqualTo(ChatbotQueryType.AI_CHAT);
        assertThat(response.message()).isEqualTo("안녕하세요 선생님!");
        verify(queryService, never()).query(any(), any());
    }

    @Test
    void runsToolThenReturnsFinalAnswer() {
        when(claudeApiClient.isAvailable()).thenReturn(true);
        when(toolRegistry.definitions()).thenReturn(List.of());
        when(claudeApiClient.createMessage(any(), any(), any()))
                .thenReturn(toolUseResponse("search_students", Map.of("name", "김민수")))
                .thenReturn(textResponse("김민수 학생은 결석 3건이에요."));
        when(toolRegistry.execute(eq(teacher), eq("search_students"), any()))
                .thenReturn(ChatbotToolResult.ok("[{\"name\":\"김민수\"}]"));

        ChatbotQueryResponse response = service.chat(teacher, request);

        assertThat(response.message()).isEqualTo("김민수 학생은 결석 3건이에요.");
        verify(toolRegistry).execute(eq(teacher), eq("search_students"), eq(Map.of("name", "김민수")));
        verify(queryService, never()).query(any(), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void sendsToolResultBackToClaude() {
        when(claudeApiClient.isAvailable()).thenReturn(true);
        when(toolRegistry.definitions()).thenReturn(List.of());
        when(claudeApiClient.createMessage(any(), any(), any()))
                .thenReturn(toolUseResponse("get_monthly_status", Map.of()))
                .thenReturn(textResponse("끝"));
        when(toolRegistry.execute(any(), any(), any())).thenReturn(ChatbotToolResult.error("해당 데이터가 없습니다"));

        service.chat(teacher, request);

        ArgumentCaptor<List<Map<String, Object>>> captor = ArgumentCaptor.forClass(List.class);
        verify(claudeApiClient, times(2)).createMessage(any(), captor.capture(), any());
        List<Map<String, Object>> secondCallMessages = captor.getAllValues().get(1);
        Map<String, Object> toolResultMessage = secondCallMessages.get(secondCallMessages.size() - 1);
        Map<String, Object> block = ((List<Map<String, Object>>) toolResultMessage.get("content")).get(0);
        assertThat(toolResultMessage.get("role")).isEqualTo("user");
        assertThat(block).containsEntry("type", "tool_result").containsEntry("tool_use_id", "toolu_1")
                .containsEntry("is_error", true).containsEntry("content", "해당 데이터가 없습니다");
    }

    @Test
    void fallsBackWhenClaudeCallFails() {
        when(claudeApiClient.isAvailable()).thenReturn(true);
        when(toolRegistry.definitions()).thenReturn(List.of());
        when(claudeApiClient.createMessage(any(), any(), any())).thenThrow(new ClaudeApiException("boom"));
        when(queryService.query(teacher, request)).thenReturn(fallback);

        assertThat(service.chat(teacher, request)).isSameAs(fallback);
    }

    @Test
    void fallsBackWhenToolLoopNeverEnds() {
        when(claudeApiClient.isAvailable()).thenReturn(true);
        when(toolRegistry.definitions()).thenReturn(List.of());
        when(claudeApiClient.createMessage(any(), any(), any())).thenReturn(toolUseResponse("get_monthly_status", Map.of()));
        when(toolRegistry.execute(any(), any(), any())).thenReturn(ChatbotToolResult.ok("{}"));
        when(queryService.query(teacher, request)).thenReturn(fallback);

        assertThat(service.chat(teacher, request)).isSameAs(fallback);
        verify(claudeApiClient, times(3)).createMessage(any(), any(), any());
    }

    @Test
    void usesRuleBasedWhenKeyIsMissing() {
        when(claudeApiClient.isAvailable()).thenReturn(false);
        when(queryService.query(teacher, request)).thenReturn(fallback);

        assertThat(service.chat(teacher, request)).isSameAs(fallback);
        verify(claudeApiClient, never()).createMessage(any(), any(), any());
    }

    @Test
    void studentTokenIsRejectedBeforeAnyCall() {
        JwtPrincipal student = new JwtPrincipal(2L, Role.STUDENT);

        assertThatThrownBy(() -> service.chat(student, request)).isInstanceOf(RoleAccessDeniedException.class);
        verify(claudeApiClient, never()).createMessage(any(), any(), any());
    }
}
