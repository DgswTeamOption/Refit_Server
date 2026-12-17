package com.option.refit.domain.chatbot.gemini;

import com.option.refit.domain.user.entity.Role;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

// Refit AI 시스템 프롬프트. {{오늘_날짜}}는 호출 시점의 Asia/Seoul 날짜로 치환한다
@Component
public class GeminiSystemPrompt {

    static final String DATE_PLACEHOLDER = "{{오늘_날짜}}";
    private static final int MAX_NAME_LENGTH = 50;
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final String template;
    private final Clock clock;

    public GeminiSystemPrompt() {
        this(Clock.system(SEOUL));
    }

    GeminiSystemPrompt(Clock clock) {
        this.template = load();
        this.clock = clock;
    }

    // 사용자 정보 없이 렌더링 (사용자를 찾지 못한 경우)
    public String render() {
        return template.replace(DATE_PLACEHOLDER, LocalDate.now(clock.withZone(SEOUL)).toString());
    }

    // 질문하는 사람의 이름과 역할을 프롬프트 맨 앞에 넣는다. 이름이 비어 있으면 넣지 않는다.
    // 이메일 등 다른 개인정보는 받지 않는다
    public String render(String userName, Role role) {
        String name = sanitizeName(userName);
        if (name.isEmpty() || role == null) {
            return render();
        }
        String title = role == Role.TEACHER ? "선생님" : "학생";
        return "지금 질문하는 사람은 " + name + " " + title + "입니다. "
                + "호칭은 '" + name + " " + title + "'처럼 불러주세요.\n\n" + render();
    }

    // 이름은 사용자가 입력한 값이라 줄바꿈 등으로 프롬프트 지시문을 끼워 넣지 못하게 한 줄로 정리한다
    static String sanitizeName(String name) {
        if (name == null) {
            return "";
        }
        String cleaned = name.replaceAll("\\p{Cntrl}", " ").replaceAll("\\s+", " ").strip();
        return cleaned.length() > MAX_NAME_LENGTH ? cleaned.substring(0, MAX_NAME_LENGTH).strip() : cleaned;
    }

    private static String load() {
        try {
            return new ClassPathResource("chatbot/system-prompt.txt")
                    .getContentAsString(StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            throw new UncheckedIOException("시스템 프롬프트를 읽을 수 없습니다", e);
        }
    }
}
