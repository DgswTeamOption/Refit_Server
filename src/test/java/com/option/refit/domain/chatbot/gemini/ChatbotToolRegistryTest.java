package com.option.refit.domain.chatbot.gemini;

import com.option.refit.domain.chatbot.dto.response.ChatbotMonthlyStatusResponse;
import com.option.refit.domain.chatbot.dto.response.ChatbotStudentResponse;
import com.option.refit.domain.chatbot.service.ChatbotMonthlyStatusService;
import com.option.refit.domain.chatbot.service.ChatbotRecommendTimeService;
import com.option.refit.domain.chatbot.service.ChatbotStudentSearchService;
import com.option.refit.domain.chatbot.service.ChatbotUnproposedStudentService;
import com.option.refit.domain.user.entity.Role;
import com.option.refit.global.error.chatbotError.exception.ChatbotStudentNotFoundException;
import com.option.refit.global.error.chatbotError.exception.NoRecommendationDataException;
import com.option.refit.global.jwt.JwtPrincipal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatbotToolRegistryTest {

    private final JwtPrincipal teacher = new JwtPrincipal(1L, Role.TEACHER);

    @Mock ChatbotStudentSearchService studentSearchService;
    @Mock ChatbotMonthlyStatusService monthlyStatusService;
    @Mock ChatbotUnproposedStudentService unproposedStudentService;
    @Mock ChatbotRecommendTimeService recommendTimeService;

    private ChatbotToolRegistry registry() {
        return new ChatbotToolRegistry(studentSearchService, monthlyStatusService, unproposedStudentService,
                recommendTimeService, JsonMapper.builder().build());
    }

    @Test
    void registersExactlyFourTools() {
        List<String> names = registry().definitions().stream().map(t -> (String) t.get("name")).toList();

        assertThat(names).containsExactly("search_students", "get_monthly_status",
                "get_unproposed_students", "recommend_makeup_time");
    }

    @Test
    void functionsWithoutParametersOmitParametersField() {
        Map<String, Object> monthly = registry().definitions().stream()
                .filter(t -> "get_monthly_status".equals(t.get("name"))).findFirst().orElseThrow();
        Map<String, Object> search = registry().definitions().stream()
                .filter(t -> "search_students".equals(t.get("name"))).findFirst().orElseThrow();

        assertThat(monthly).doesNotContainKey("parameters");
        assertThat(search).containsKey("parameters");
    }

    @Test
    void searchStudentsUsesLoggedInTeacherAndReturnsJson() {
        when(studentSearchService.searchStudents(teacher, "김민수")).thenReturn(List.of(
                new ChatbotStudentResponse(2L, "김민수", null, 10L, "수학반", 3, 1, LocalDate.of(2026, 12, 1))));

        ChatbotToolResult result = registry().execute(teacher, "search_students", Map.of("name", "김민수"));

        assertThat(result.isError()).isFalse();
        assertThat(result.content()).contains("김민수").contains("\"absenceCount\":3").contains("2026-12-01");
    }

    @Test
    void monthlyStatusReturnsCounts() {
        when(monthlyStatusService.getMonthlyStatus(teacher))
                .thenReturn(new ChatbotMonthlyStatusResponse(2026, 12, 5, 3, 1));

        ChatbotToolResult result = registry().execute(teacher, "get_monthly_status", Map.of());

        assertThat(result.content()).contains("\"absenceCount\":5").contains("\"pendingMakeupCount\":1");
    }

    @Test
    void classIdIsPassedToRecommendation() {
        when(recommendTimeService.recommend(teacher, 10L)).thenReturn(List.of());

        registry().execute(teacher, "recommend_makeup_time", Map.of("class_id", 10));

        verify(recommendTimeService).recommend(teacher, 10L);
    }

    @Test
    void noRecommendationDataBecomesNoDataError() {
        when(recommendTimeService.recommend(teacher, null)).thenThrow(new NoRecommendationDataException());

        ChatbotToolResult result = registry().execute(teacher, "recommend_makeup_time", Map.of());

        assertThat(result.isError()).isTrue();
        assertThat(result.content()).isEqualTo("해당 데이터가 없습니다");
    }

    @Test
    void businessExceptionBecomesErrorResultNotThrown() {
        when(studentSearchService.searchStudents(teacher, "없는학생")).thenThrow(new ChatbotStudentNotFoundException());

        ChatbotToolResult result = registry().execute(teacher, "search_students", Map.of("name", "없는학생"));

        assertThat(result.isError()).isTrue();
        assertThat(result.content()).contains("찾을 수 없습니다");
    }

    @Test
    void unknownToolIsError() {
        assertThat(registry().execute(teacher, "delete_everything", Map.of()).isError()).isTrue();
    }
}
