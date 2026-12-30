package com.cvlens.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.json.JsonMapper;

/**
 * Gemini API'sini taklit eden, testin içinde çalışan küçük HTTP sunucusu.
 * Her model için ayrı yanıt tanımlanır; tanımsız modele 404 döner. Gelen istekler denetim için saklanır.
 */
public class FakeGemini implements AutoCloseable {

    public static final String PRIMARY = "primary-model";
    public static final String FALLBACK = "fallback-model";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** Sunucuya ulaşan bir istek. */
    public record Request(String model, String method, String apiKey, String body) {
    }

    private record Reply(int status, String body, long stallMillis) {
    }

    private final HttpServer server;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Map<String, Reply> replies = new ConcurrentHashMap<>();
    private final Map<String, Queue<Reply>> queued = new ConcurrentHashMap<>();
    private final List<Request> requests = new CopyOnWriteArrayList<>();

    public FakeGemini() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext("/", this::handle);
        server.setExecutor(executor);
        server.start();
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** Modelin geçerli bir değerlendirme döndürmesini sağlar. */
    public void review(String model, int score, String... suggestions) {
        respond(model, 200, envelope("STOP", answer(score, suggestions)));
    }

    public void respond(String model, int status, String body) {
        replies.put(model, new Reply(status, body, 0));
    }

    /** Tek seferlik yanıt ekler; sıradakiler bitince {@link #respond} ile verilen yanıta dönülür. */
    public void enqueue(String model, int status, String body) {
        queued.computeIfAbsent(model, key -> new ConcurrentLinkedQueue<>()).add(new Reply(status, body, 0));
    }

    /** Başlıkları hemen gönderir ama gövdeyi verilen süre boyunca tamamlamaz. */
    public void stall(String model, int status, long millis) {
        replies.put(model, new Reply(status, "{", millis));
    }

    /** Geçerli bir değerlendirme döndürür, ancak yanıtı verilen süre geçince tamamlar. */
    public void slowReview(String model, long millis, int score, String... suggestions) {
        replies.put(model, new Reply(200, envelope("STOP", answer(score, suggestions)), millis));
    }

    /** Modelin ürettiği JSON metni. */
    public static String answer(int score, String... suggestions) {
        return JSON.writeValueAsString(Map.of("score", score, "suggestions", List.of(suggestions)));
    }

    /** Verilen metin parçalarını Gemini'nin yanıt zarfına koyar. */
    public static String envelope(String finishReason, String... texts) {
        return JSON.writeValueAsString(Map.of("candidates", List.of(Map.of(
                "finishReason", finishReason,
                "content", Map.of("parts", List.of(texts).stream().map(text -> Map.of("text", text)).toList())))));
    }

    public List<Request> requests() {
        return List.copyOf(requests);
    }

    public void reset() {
        replies.clear();
        queued.clear();
        requests.clear();
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String model = exchange.getRequestURI().getPath()
                    .replaceFirst("^/v1beta/models/(.+):generateContent$", "$1");
            requests.add(new Request(model, exchange.getRequestMethod(),
                    exchange.getRequestHeaders().getFirst("x-goog-api-key"),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));

            Reply next = queued.getOrDefault(model, new ConcurrentLinkedQueue<>()).poll();
            Reply reply = next != null ? next : replies.getOrDefault(model, new Reply(404, "{}", 0));
            byte[] body = reply.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(reply.status(), 0);
            exchange.getResponseBody().write(body);
            exchange.getResponseBody().flush();
            Thread.sleep(reply.stallMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
