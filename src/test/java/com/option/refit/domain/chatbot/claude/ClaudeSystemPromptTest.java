package com.option.refit.domain.chatbot.claude;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class ClaudeSystemPromptTest {

    @Test
    void replacesDateWithSeoulDate() {
        // UTC 2026-12-16 16:00 = 서울 2026-12-17 01:00
        Clock clock = Clock.fixed(Instant.parse("2026-12-16T16:00:00Z"), ZoneId.of("UTC"));

        String prompt = new ClaudeSystemPrompt(clock).render();

        assertThat(prompt).contains("2026-12-17 (한국 시간 기준)");
        assertThat(prompt).doesNotContain(ClaudeSystemPrompt.DATE_PLACEHOLDER);
    }

    @Test
    void containsBlockedTopicSentenceAndNoApiKey() {
        String prompt = new ClaudeSystemPrompt().render();

        assertThat(prompt).contains("수업과 관련되지 않은 대화입니다.");
        assertThat(prompt.toLowerCase()).doesNotContain("api-key").doesNotContain("sk-ant");
    }
}
