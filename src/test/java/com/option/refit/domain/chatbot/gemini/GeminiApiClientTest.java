package com.option.refit.domain.chatbot.gemini;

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

class GeminiApiClientTest {

    private HttpServer server;
    private final AtomicReference<com.sun.net.httpserver.Headers> receivedHeaders = new AtomicReference<>();
    private final AtomicReference<String> receivedBody = new AtomicReference<>();
    private final AtomicReference<String> receivedPath = new AtomicReference<>();
    private volatile int status = 200;
    private volatile String responseBody = "{\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[{\"text\":\"안녕하세요\"}]}}]}";

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress(java.net.InetAddress.getByName("127.0.0.1"), 0), 0);
        server.createContext("/v1beta/models", exchange -> {
            receivedPath.set(exchange.getRequestURI().getPath());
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

    private GeminiApiClient client(String apiKey) {
        return new GeminiApiClient(new GeminiProperties(apiKey, "http://127.0.0.1:" + server.getAddress().getPort(),
                "test-model", 1024, 5, 5));
    }

    @Test
    void sendsRequiredHeadersAndBody() {
        Map<String, Object> response = client("test-key").generateContent("시스템",
                List.of(Map.of("role", "user", "parts", List.of(Map.of("text", "안녕")))),
                List.of(Map.of("name", "get_monthly_status", "description", "집계")));

        assertThat(response).containsKey("candidates");
        assertThat(receivedPath.get()).isEqualTo("/v1beta/models/test-model:generateContent");
        assertThat(receivedHeaders.get().getFirst("x-goog-api-key")).isEqualTo("test-key");
        assertThat(receivedBody.get()).contains("\"systemInstruction\"").contains("시스템")
                .contains("\"functionDeclarations\"").contains("\"maxOutputTokens\":1024");
    }

    @Test
    void throwsWhenApiReturnsError() {
        status = 500;
        responseBody = "{\"error\":\"boom\"}";

        assertThatThrownBy(() -> client("test-key").generateContent("s", List.of(), List.of()))
                .isInstanceOf(GeminiApiException.class)
                .hasMessageNotContaining("test-key");
    }

    @Test
    void throwsWithoutApiKeyAndNeverCallsServer() {
        GeminiApiClient client = client("");

        assertThat(client.isAvailable()).isFalse();
        assertThatThrownBy(() -> client.generateContent("s", List.of(), List.of()))
                .isInstanceOf(GeminiApiException.class);
        assertThat(receivedBody.get()).isNull();
    }
}
