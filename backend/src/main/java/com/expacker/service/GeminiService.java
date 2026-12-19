package com.expacker.service;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.*;

@Service
@Slf4j
public class GeminiService {

    private final RestClient restClient;
    private final String apiKey;
    private final String model;
    private final List<String> fallbackModels;
    private final String apiBaseUrl;

    public GeminiService(
            String apiKey,
            String model,
            String apiBaseUrl,
            int timeoutMs
    ) {
        this(apiKey, model, "", apiBaseUrl, timeoutMs);
    }

    @Autowired
    public GeminiService(
            @Value("${gemini.api-key:}") String apiKey,
            @Value("${gemini.model:gemini-3.5-flash-lite}") String model,
            @Value("${gemini.fallback-model:gemini-3.1-flash-lite,gemini-3-flash-preview}") String fallbackModelsCsv,
            @Value("${gemini.api-url:https://generativelanguage.googleapis.com/v1beta/models}") String apiBaseUrl,
            @Value("${gemini.timeout-ms:20000}") int timeoutMs
    ) {
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.model = model != null && !model.isBlank() ? model.trim() : "gemini-3.5-flash-lite";
        this.fallbackModels = fallbackModelsCsv == null ? List.of()
                : Arrays.stream(fallbackModelsCsv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty() && !s.equalsIgnoreCase(this.model))
                .distinct()
                .toList();
        this.apiBaseUrl = apiBaseUrl != null ? apiBaseUrl.trim().replaceAll("/+$", "") : "https://generativelanguage.googleapis.com/v1beta/models";

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout((int) Duration.ofMillis(Math.min(timeoutMs, 10000)).toMillis());
        requestFactory.setReadTimeout((int) Duration.ofMillis(timeoutMs).toMillis());

        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    public boolean isConfigured() {
        return !apiKey.isBlank() && !"your_gemini_api_key".equalsIgnoreCase(apiKey);
    }

    public String getConfiguredModel() {
        return model;
    }

    public Optional<String> generateAssistantReply(
            String systemInstruction,
            List<Map<String, String>> historyTurns,
            String userPromptWithContext
    ) {
        if (!isConfigured()) {
            return Optional.empty();
        }

        Map<String, Object> payload = buildRequestPayload(systemInstruction, historyTurns, userPromptWithContext);

        Optional<String> primaryResult = callModel(model, payload);
        if (primaryResult.isPresent()) {
            return primaryResult;
        }

        for (String candidateFallback : fallbackModels) {
            log.info("Retrying Gemini request with fallback model: {}", candidateFallback);
            Optional<String> fallbackResult = callModel(candidateFallback, payload);
            if (fallbackResult.isPresent()) {
                return fallbackResult;
            }
        }

        return Optional.empty();
    }

    private Map<String, Object> buildRequestPayload(
            String systemInstruction,
            List<Map<String, String>> historyTurns,
            String userPromptWithContext
    ) {
        List<Map<String, Object>> contents = new ArrayList<>();
        if (historyTurns != null) {
            for (Map<String, String> turn : historyTurns) {
                String role = "ASSISTANT".equalsIgnoreCase(turn.get("role")) ? "model" : "user";
                String text = turn.get("message");
                if (text != null && !text.isBlank()) {
                    contents.add(Map.of(
                            "role", role,
                            "parts", List.of(Map.of("text", text))
                    ));
                }
            }
        }
        contents.add(Map.of(
                "role", "user",
                "parts", List.of(Map.of("text", userPromptWithContext))
        ));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("system_instruction", Map.of(
                "parts", List.of(Map.of("text", systemInstruction))
        ));
        payload.put("contents", contents);
        payload.put("generationConfig", Map.of(
                "temperature", 0.3,
                "maxOutputTokens", 1024
        ));
        return payload;
    }

    private Optional<String> callModel(String targetModel, Map<String, Object> payload) {
        String endpoint = String.format("%s/%s:generateContent", apiBaseUrl, targetModel);
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                JsonNode response = restClient.post()
                        .uri(endpoint)
                        .header("x-goog-api-key", apiKey)
                        .header("Connection", "close")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(payload)
                        .retrieve()
                        .body(JsonNode.class);

                Optional<String> extracted = extractTextFromResponse(response);
                if (extracted.isPresent()) {
                    return extracted;
                }
                log.warn("Gemini API returned an empty or unexpected payload structure for model {}.", targetModel);
                return Optional.empty();
            } catch (RestClientResponseException ex) {
                log.warn("Gemini API returned HTTP {} for model {}: will fall back.",
                        ex.getStatusCode().value(), targetModel);
                return Optional.empty();
            } catch (ResourceAccessException ex) {
                Throwable cause = ex.getCause();
                String detail = cause != null
                        ? cause.getClass().getSimpleName() + " (" + cause.getMessage() + ")"
                        : ex.getMessage();
                if (attempt == 1 && cause instanceof javax.net.ssl.SSLException) {
                    log.debug("Transient SSL alert for model {}, retrying once: {}", targetModel, detail);
                    continue;
                }
                log.warn("Gemini API transport error ({}) for model {}: will fall back.", detail, targetModel);
                return Optional.empty();
            } catch (Exception ex) {
                Throwable cause = ex.getCause();
                String detail = cause != null
                        ? cause.getClass().getSimpleName() + " (" + cause.getMessage() + ")"
                        : ex.getMessage();
                log.warn("Gemini API call unavailable ({} - {}) for model {}: will fall back.",
                        ex.getClass().getSimpleName(), detail, targetModel);
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    public Optional<String> extractTextFromResponse(JsonNode response) {
        if (response == null || !response.has("candidates") || !response.get("candidates").isArray()
                || response.get("candidates").isEmpty()) {
            return Optional.empty();
        }
        JsonNode parts = response.get("candidates").get(0).path("content").path("parts");
        if (!parts.isArray() || parts.isEmpty()) {
            return Optional.empty();
        }
        StringBuilder sb = new StringBuilder();
        for (JsonNode part : parts) {
            // Skip internal reasoning/thought parts emitted by Gemini thinking models
            if (part.path("thought").asBoolean(false)) {
                continue;
            }
            String text = part.path("text").asText("");
            if (!text.isBlank()) {
                if (!sb.isEmpty()) {
                    sb.append("\n");
                }
                sb.append(text.trim());
            }
        }
        return sb.isEmpty() ? Optional.empty() : Optional.of(sb.toString());
    }
}
