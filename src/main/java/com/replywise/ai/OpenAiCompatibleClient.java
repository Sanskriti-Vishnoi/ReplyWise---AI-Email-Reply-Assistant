package com.replywise.ai;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Talks to any "OpenAI-compatible" chat API (Groq, OpenRouter, Gemini's compatibility endpoint, Ollama, ...).
 * Switching provider = changing 3 environment variables (AI_BASE_URL, AI_API_KEY, AI_MODEL), no code change.
 */
@Component
public class OpenAiCompatibleClient implements AiClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleClient.class);

    private final WebClient webClient;
    private final String apiKey;
    private final String model;
    private final Duration timeout;

    public OpenAiCompatibleClient(WebClient.Builder builder,
                                  @Value("${ai.base-url}") String baseUrl,
                                  @Value("${ai.api-key}") String apiKey,
                                  @Value("${ai.model}") String model,
                                  @Value("${ai.timeout-seconds}") long timeoutSeconds) {
        String cleanBase = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.webClient = builder.baseUrl(cleanBase).build();
        this.apiKey = apiKey;
        this.model = model;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
    }

    @Override
    public String generate(String systemPrompt, String userPrompt) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The AI service is not configured on this server.");
        }

        Map<String, Object> body = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)));

        JsonNode response;
        try {
            response = webClient.post()
                    .uri("/chat/completions")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block(timeout);
        } catch (WebClientResponseException e) {
            // Log only the status. Never log the key, and never forward the provider's raw error text to the user.
            log.warn("AI provider returned HTTP {}", e.getStatusCode().value());
            if (e.getStatusCode().value() == 429) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "The AI service is busy right now. Please try again shortly.");
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The AI service is not available right now.");
        } catch (WebClientRequestException e) {
            log.warn("Could not reach AI provider: {}", e.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The AI service is not available right now.");
        } catch (IllegalStateException e) {
            // Reactor's block(timeout) throws this when the time limit is exceeded
            log.warn("AI call timed out after {} s", timeout.toSeconds());
            throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT, "The AI service took too long to respond.");
        }

        return extractText(response);
    }

    private String extractText(JsonNode response) {
        String content = response == null ? ""
                : response.path("choices").path(0).path("message").path("content").asText("");
        // Some reasoning models put their "thinking" in <think>...</think>; the user should only see the answer
        String result = content.replaceAll("(?s)<think>.*?</think>", "").trim();
        if (result.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "The AI could not produce a reply for this email. Try rewording it.");
        }
        return result;
    }
}
