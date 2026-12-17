package com.option.refit.domain.chatbot.claude;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClaudeApiClientTest {

    private HttpServer server;
    private final AtomicReference<com.sun.net.httpserver.Headers> receivedHeaders = new AtomicReference<>();
    private final AtomicReference<String> receivedBody = new AtomicReference<>();
    private volatile int status = 200;
    private volatile String responseBody = "{\"stop_reason\":\"end_turn\",\"content\":[{\"type\":\"text\",\"text\":\"안녕하세요\"}]}";

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/v1/messages", exchange -> {
            receivedHeaders.set(exchange.getRequestHeaders());
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private ClaudeApiClient client(String apiKey) {
        return new ClaudeApiClient(new ClaudeProperties(apiKey, "http://localhost:" + server.getAddress().getPort(),
                "claude-haiku-5-5", "2026-10-21", 1024, 5, 5));
    }

    @Test
    void sendsRequiredHeadersAndBody() {
        Map<String, Object> response = client("test-key").createMessage("시스템",
                List.of(Map.of("role", "user", "content", "안녕")), List.of());

        assertThat(response.get("stop_reason")).isEqualTo("end_turn");
        assertThat(receivedHeaders.get().getFirst("x-api-key")).isEqualTo("test-key");
        assertThat(receivedHeaders.get().getFirst("anthropic-version")).isEqualTo("2026-10-21");
        assertThat(receivedBody.get()).contains("\"model\":\"claude-haiku-5-5\"").contains("\"system\":\"시스템\"");
    }

    @Test
    void throwsWhenApiReturnsError() {
        status = 500;
        responseBody = "{\"error\":\"boom\"}";

        assertThatThrownBy(() -> client("test-key").createMessage("s", List.of(), List.of()))
                .isInstanceOf(ClaudeApiException.class)
                .hasMessageNotContaining("test-key");
    }

    @Test
    void throwsWithoutApiKeyAndNeverCallsServer() {
        ClaudeApiClient client = client("");

        assertThat(client.isAvailable()).isFalse();
        assertThatThrownBy(() -> client.createMessage("s", List.of(), List.of()))
                .isInstanceOf(ClaudeApiException.class);
        assertThat(receivedBody.get()).isNull();
    }
}
