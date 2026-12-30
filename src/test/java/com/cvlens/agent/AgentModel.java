package com.cvlens.agent;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Test ajanının Gemini bağlantısı. Modeller sırayla denenir. Uygulamanın kendi {@code GeminiReviewer}'ından
 * bilerek ayrıdır: test eden kod, test edilen koda dayanmasın.
 */
class AgentModel {

    /** Hiçbir modelden yanıt alınamadı; mesaj raporda gösterilir, anahtarı içermez. */
    static class UnavailableException extends Exception {
        UnavailableException(String message) {
            super(message);
        }
    }

    record Answer(String model, String text) {
    }

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();
    private final String apiKey;
    private final String baseUrl;
    private final List<String> models;
    private final Duration timeoutPerModel;

    AgentModel(String apiKey, String baseUrl, List<String> models, Duration timeoutPerModel) {
        this.apiKey = apiKey.strip();
        this.baseUrl = baseUrl;
        this.models = models;
        this.timeoutPerModel = timeoutPerModel;
    }

    /** Verilen şemaya uygun JSON metni ister. */
    Answer ask(String instructions, Object input, Map<String, Object> schema) throws UnavailableException {
        if (apiKey.isEmpty()) {
            throw new UnavailableException("GEMINI_API_KEY tanımlı değil");
        }
        String body = json.writeValueAsString(Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", instructions))),
                "contents", List.of(Map.of("role", "user",
                        "parts", List.of(Map.of("text", json.writeValueAsString(input))))),
                "generationConfig", Map.of("responseMimeType", "application/json", "responseJsonSchema", schema)));
        StringBuilder failures = new StringBuilder();
        for (String model : models) {
            try {
                return new Answer(model, send(model, body));
            } catch (IOException e) {
                failures.append(failures.isEmpty() ? "" : "; ").append(model).append(": ").append(e.getMessage());
            }
        }
        throw new UnavailableException(failures.toString());
    }

    private String send(String model, String body) throws IOException {
        CompletableFuture<HttpResponse<String>> call =
                http.sendAsync(request(model, body), HttpResponse.BodyHandlers.ofString());
        try {
            HttpResponse<String> response = call.get(timeoutPerModel.toMillis(), TimeUnit.MILLISECONDS);
            if (response.statusCode() != 200) {
                throw new IOException("HTTP " + response.statusCode());
            }
            return answerText(response.body());
        } catch (TimeoutException e) {
            throw new IOException(timeoutPerModel.toSeconds() + " sn içinde yanıt vermedi");
        } catch (ExecutionException e) {
            throw new IOException("bağlanılamadı");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("istek kesildi");
        } finally {
            call.cancel(true);
        }
    }

    private HttpRequest request(String model, String body) throws IOException {
        try {
            return HttpRequest.newBuilder(URI.create(baseUrl + "/v1beta/models/" + model + ":generateContent"))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
        } catch (IllegalArgumentException e) {
            // Özgün mesaj anahtarı içerir.
            throw new IOException("istek oluşturulamadı; API anahtarını kontrol edin");
        }
    }

    private String answerText(String body) throws IOException {
        try {
            JsonNode candidate = json.readTree(body).path("candidates").path(0);
            StringBuilder text = new StringBuilder();
            for (JsonNode part : candidate.path("content").path("parts")) {
                if (!part.path("thought").asBoolean(false)) {
                    text.append(part.path("text").asString(""));
                }
            }
            if ("STOP".equals(candidate.path("finishReason").asString("")) && !text.isEmpty()) {
                return text.toString();
            }
        } catch (JacksonException e) {
            // Aşağıdaki ortak hataya düşer.
        }
        throw new IOException("yanıt beklenen biçimde değil");
    }
}
