package com.replywise.ai;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

/** Tests the client against a fake AI server on localhost, no real API key needed. */
class OpenAiCompatibleClientTest {

    private MockWebServer server;

    @BeforeEach
    void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
    }

    @AfterEach
    void tearDown() throws IOException {
        server.shutdown();
    }

    private OpenAiCompatibleClient client(String apiKey) {
        String baseUrl = "http://" + server.getHostName() + ":" + server.getPort();
        return new OpenAiCompatibleClient(WebClient.builder(), baseUrl, apiKey, "test-model", 5);
    }

    private MockResponse json(int status, String body) {
        return new MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(body);
    }

    private String completion(String content) {
        return "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":" + quote(content) + "}}]}";
    }

    private String quote(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }

    @Test
    void returnsTrimmedTextAndSendsCorrectRequest() throws Exception {
        server.enqueue(json(200, completion("  Hello there  ")));

        String result = client("test-key").generate("SYSTEM-PROMPT", "USER-PROMPT");

        assertEquals("Hello there", result);
        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/chat/completions", request.getPath());
        assertEquals("Bearer test-key", request.getHeader("Authorization"));
        String body = request.getBody().readUtf8();
        assertTrue(body.contains("test-model"));
        assertTrue(body.contains("SYSTEM-PROMPT"));
        assertTrue(body.contains("USER-PROMPT"));
        assertTrue(body.contains("\"system\""));
        assertTrue(body.contains("\"user\""));
    }

    @Test
    void stripsThinkingBlocksFromReasoningModels() {
        server.enqueue(json(200, completion("<think>let me plan the reply\nstep 2</think>\n\nDear Sam, thanks!")));

        assertEquals("Dear Sam, thanks!", client("test-key").generate("s", "u"));
    }

    @Test
    void rateLimitFromProviderBecomesServiceUnavailable() {
        server.enqueue(json(429, "{\"error\":{\"message\":\"quota\"}}"));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> client("test-key").generate("s", "u"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
    }

    @Test
    void serverErrorBecomesBadGatewayWithoutLeakingDetails() {
        server.enqueue(json(500, "{\"error\":{\"message\":\"secret internal detail\"}}"));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> client("test-key").generate("s", "u"));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
        assertFalse(String.valueOf(ex.getReason()).contains("secret internal detail"));
    }

    @Test
    void rejectedApiKeyBecomesBadGateway() {
        server.enqueue(json(401, "{\"error\":{\"message\":\"Invalid API key\"}}"));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> client("bad-key").generate("s", "u"));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
    }

    @Test
    void emptyChoicesBecomeBadGateway() {
        server.enqueue(json(200, "{\"choices\":[]}"));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> client("test-key").generate("s", "u"));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
    }

    @Test
    void nullContentBecomesBadGateway() {
        server.enqueue(json(200, "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":null}}]}"));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> client("test-key").generate("s", "u"));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
    }

    @Test
    void answerThatIsOnlyThinkingBecomesBadGateway() {
        server.enqueue(json(200, completion("<think>only thoughts</think>")));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> client("test-key").generate("s", "u"));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
    }

    @Test
    void missingApiKeyFailsFastWithoutCallingTheProvider() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> client("").generate("s", "u"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
        assertEquals(0, server.getRequestCount());
    }
}
