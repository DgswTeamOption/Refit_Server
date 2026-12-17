package com.option.refit.domain.chatbot.gemini;

import com.option.refit.domain.chatbot.dto.response.ChatbotRecommendedTimeResponse;
import com.option.refit.domain.chatbot.service.ChatbotMonthlyStatusService;
import com.option.refit.domain.chatbot.service.ChatbotRecommendTimeService;
import com.option.refit.domain.chatbot.service.ChatbotStudentSearchService;
import com.option.refit.domain.chatbot.service.ChatbotUnproposedStudentService;
import com.option.refit.global.error.CustomException;
import com.option.refit.global.error.chatbotError.exception.NoRecommendationDataException;
import com.option.refit.global.jwt.JwtPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// 기존 Chatbot 서비스 4개를 Gemini 함수(tool)로 등록하고 실행한다.
// 조회 대상 선생님은 모델 입력이 아니라 로그인한 principal로만 정해진다 (모델이 다른 선생님을 지정할 수 없다)
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatbotToolRegistry {

    static final String SEARCH_STUDENTS = "search_students";
    static final String GET_MONTHLY_STATUS = "get_monthly_status";
    static final String GET_UNPROPOSED_STUDENTS = "get_unproposed_students";
    static final String RECOMMEND_MAKEUP_TIME = "recommend_makeup_time";

    static final String NO_DATA_MESSAGE = "해당 데이터가 없습니다";

    private final ChatbotStudentSearchService studentSearchService;
    private final ChatbotMonthlyStatusService monthlyStatusService;
    private final ChatbotUnproposedStudentService unproposedStudentService;
    private final ChatbotRecommendTimeService recommendTimeService;
    private final JsonMapper jsonMapper;

    // Gemini functionDeclarations에 그대로 넣는 정의
    public List<Map<String, Object>> definitions() {
        return List.of(
                tool(SEARCH_STUDENTS,
                        "선생님 본인 수업의 학생 중 이름에 검색어가 포함된 학생의 결석·보강 현황을 조회합니다.",
                        Map.of("name", Map.of("type", "STRING", "description", "학생 이름 또는 이름 일부")),
                        List.of("name")),
                tool(GET_MONTHLY_STATUS,
                        "이번 달 선생님 본인 수업의 결석(승인) 건수와 보강 건수(승인/대기)를 집계합니다.",
                        Map.of(), List.of()),
                tool(GET_UNPROPOSED_STUDENTS,
                        "결석했지만 같은 수업에 보강 신청이 아직 없는 학생을 최근 결석 순으로 조회합니다.",
                        Map.of(), List.of()),
                tool(RECOMMEND_MAKEUP_TIME,
                        "학생들의 신청이 많은 보강 시간대를 최대 3개 추천합니다. class_id를 생략하면 본인의 전체 수업이 대상입니다.",
                        Map.of("class_id", Map.of("type", "INTEGER", "description", "수업 ID (선택)")),
                        List.of())
        );
    }

    // 실패해도 예외를 던지지 않고 is_error 결과로 돌려줘서, 모델이 "데이터가 없습니다" 등으로 자연스럽게 답하게 한다
    public ChatbotToolResult execute(JwtPrincipal principal, String toolName, Map<String, Object> input) {
        try {
            Object result = switch (toolName) {
                case SEARCH_STUDENTS -> studentSearchService.searchStudents(principal, stringValue(input, "name"));
                case GET_MONTHLY_STATUS -> monthlyStatusService.getMonthlyStatus(principal);
                case GET_UNPROPOSED_STUDENTS -> unproposedStudentService.getUnproposedStudents(principal);
                case RECOMMEND_MAKEUP_TIME -> recommend(principal, input);
                default -> null;
            };
            if (result == null) {
                return ChatbotToolResult.error("알 수 없는 도구입니다: " + toolName);
            }
            return ChatbotToolResult.ok(jsonMapper.writeValueAsString(result));
        } catch (NoRecommendationDataException e) {
            return ChatbotToolResult.error(NO_DATA_MESSAGE);
        } catch (CustomException e) {
            return ChatbotToolResult.error(e.getMessage());
        } catch (RuntimeException e) {
            log.warn("챗봇 tool 실행 실패: tool={}", toolName, e);
            return ChatbotToolResult.error("데이터를 조회하지 못했습니다");
        }
    }

    private List<ChatbotRecommendedTimeResponse> recommend(JwtPrincipal principal, Map<String, Object> input) {
        Object classId = input == null ? null : input.get("class_id");
        return recommendTimeService.recommend(principal, classId instanceof Number n ? n.longValue() : null);
    }

    private String stringValue(Map<String, Object> input, String key) {
        Object value = input == null ? null : input.get(key);
        return value == null ? null : value.toString();
    }

    // 매개변수가 없는 함수는 parameters를 생략한다 (빈 properties는 Gemini가 거절한다)
    private Map<String, Object> tool(String name, String description, Map<String, Object> properties,
                                     List<String> required) {
        Map<String, Object> declaration = new HashMap<>();
        declaration.put("name", name);
        declaration.put("description", description);
        if (!properties.isEmpty()) {
            Map<String, Object> parameters = new HashMap<>();
            parameters.put("type", "OBJECT");
            parameters.put("properties", properties);
            if (!required.isEmpty()) {
                parameters.put("required", required);
            }
            declaration.put("parameters", parameters);
        }
        return declaration;
    }
}
