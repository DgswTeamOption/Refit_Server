package com.option.refit.domain.chatbot.gemini;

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

    public String render() {
        return template.replace(DATE_PLACEHOLDER, LocalDate.now(clock.withZone(SEOUL)).toString());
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
