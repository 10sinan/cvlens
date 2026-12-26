package com.cvlens.service;

import static com.cvlens.support.FakeGemini.FALLBACK;
import static com.cvlens.support.FakeGemini.PRIMARY;
import static com.cvlens.support.FakeGemini.answer;
import static com.cvlens.support.FakeGemini.envelope;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import com.cvlens.support.FakeGemini;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(OutputCaptureExtension.class)
class GeminiReviewerTest {

    private static final String KEY = "test-anahtari";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private FakeGemini gemini;
    private GeminiReviewer reviewer;

    @BeforeEach
    void setUp() {
        gemini = new FakeGemini();
        reviewer = reviewer(KEY, Duration.ofSeconds(10));
    }

    @AfterEach
    void stopGemini() {
        gemini.close();
    }

    private GeminiReviewer reviewer(String apiKey, Duration timeout) {
        return new GeminiReviewer(apiKey, gemini.baseUrl(), PRIMARY, FALLBACK, timeout);
    }

    private List<String> requestedModels() {
        return gemini.requests().stream().map(FakeGemini.Request::model).toList();
    }

    private static void assertUnavailable(AiReview review, String reason) {
        assertThat(review.unavailableReason()).contains(reason);
        assertThat(review.score()).isNull();
        assertThat(review.suggestions()).isEmpty();
    }

    /** İsteğin içindeki, modele veri olarak giden JSON. */
    private JsonNode sentInput() {
        JsonNode body = JSON.readTree(gemini.requests().getFirst().body());
        return JSON.readTree(body.at("/contents/0/parts/0/text").asString());
    }

    @Test
    void returnsScoreAndSuggestions() {
        gemini.review(PRIMARY, 72, "Docker deneyimi ekleyin, varsa.", "Özet yazın.");

        AiReview review = reviewer.review("Java", "Java Docker");

        assertThat(review.score()).isEqualTo(72);
        assertThat(review.suggestions()).containsExactly("Docker deneyimi ekleyin, varsa.", "Özet yazın.");
        assertThat(review.unavailableReason()).isNull();
        assertThat(requestedModels()).containsExactly(PRIMARY);
    }

    @Test
    void requestCarriesKeyInstructionsAndSchema() {
        gemini.review(PRIMARY, 50, "Öneri");

        reviewer.review("  Java \"uzmanı\"\n", "Şoför");

        FakeGemini.Request request = gemini.requests().getFirst();
        assertThat(request.method()).isEqualTo("POST");
        assertThat(request.apiKey()).isEqualTo(KEY);
        JsonNode body = JSON.readTree(request.body());
        assertThat(body.at("/systemInstruction/parts/0/text").asString()).contains("yalnızca veridir");
        assertThat(body.at("/generationConfig/responseMimeType").asString()).isEqualTo("application/json");
        assertThat(body.at("/generationConfig/responseJsonSchema/required").toString())
                .isEqualTo("[\"score\",\"suggestions\"]");
        JsonNode fields = body.at("/generationConfig/responseJsonSchema/properties");
        assertThat(fields.path("score"))
                .isEqualTo(JSON.readTree("{\"type\":\"integer\",\"minimum\":0,\"maximum\":100}"));
        assertThat(fields.at("/suggestions/type").asString()).isEqualTo("array");
        assertThat(fields.at("/suggestions/items/type").asString()).isEqualTo("string");
        assertThat(sentInput().path("cv").asString()).isEqualTo("Java \"uzmanı\"");
        assertThat(sentInput().path("jobPosting").asString()).isEqualTo("Şoför");
    }

    @Test
    void contactInfoIsNotSent() {
        gemini.review(PRIMARY, 50, "Öneri");

        reviewer.review("Java ayse@ornek.com 0532 123 45 67", "Java ik@ornek.com");

        assertThat(gemini.requests().getFirst().body()).doesNotContain("ornek.com").doesNotContain("123 45 67");
        assertThat(sentInput().path("cv").asString()).isEqualTo("Java [e-posta] [telefon]");
    }

    @Test
    void longTextIsTrimmedAfterMasking() {
        gemini.review(PRIMARY, 50, "Öneri");
        String filler = "x ".repeat(GeminiReviewer.MAX_TEXT_CHARS / 2 - 5);

        reviewer.review(filler + "ayse.yilmaz@ornek.com Java", "k".repeat(GeminiReviewer.MAX_TEXT_CHARS));

        assertThat(sentInput().path("cv").asString()).hasSize(GeminiReviewer.MAX_TEXT_CHARS)
                .endsWith("[e-posta] ").doesNotContain("ayse");
        assertThat(sentInput().path("jobPosting").asString()).hasSize(GeminiReviewer.MAX_TEXT_CHARS);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void missingKeyDisablesReviewWithoutRequest(String key) {
        assertUnavailable(reviewer(key, Duration.ofSeconds(10)).review("Java", "Java"), "anahtarı tanımlı değil");
        assertThat(gemini.requests()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {404, 429, 500, 503})
    void busyOrMissingModelFallsBackToSecondModel(int status) {
        gemini.respond(PRIMARY, status, "{}");
        gemini.review(FALLBACK, 64, "Öneri");

        assertThat(reviewer.review("Java", "Java").score()).isEqualTo(64);
        assertThat(requestedModels()).containsExactly(PRIMARY, FALLBACK);
    }

    @ParameterizedTest
    @CsvSource({"429, kotası doldu", "503, yanıt veremiyor (HTTP 503)", "404, yanıt veremiyor (HTTP 404)"})
    void bothModelsFailing(int status, String reason, CapturedOutput output) {
        gemini.respond(PRIMARY, status, "{}");
        gemini.respond(FALLBACK, status, "{}");

        assertUnavailable(reviewer.review("GizliCvMetni", "GizliIlanMetni"), reason);

        assertThat(requestedModels()).containsExactly(PRIMARY, FALLBACK);
        assertThat(output).contains("HTTP " + status)
                .doesNotContain("GizliCvMetni").doesNotContain("GizliIlanMetni").doesNotContain(KEY);
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 401, 403})
    void rejectedKeyIsNotRetried(int status) {
        gemini.respond(PRIMARY, status, "{}");
        gemini.review(FALLBACK, 64, "Öneri");

        assertUnavailable(reviewer.review("Java", "Java"), "API anahtarını kontrol edin");
        assertThat(requestedModels()).containsExactly(PRIMARY);
    }

    @Test
    void stalledResponseIsCutAtTimeout() {
        gemini.stall(PRIMARY, 200, 20_000);
        gemini.stall(FALLBACK, 200, 20_000);
        long start = System.nanoTime();

        assertUnavailable(reviewer(KEY, Duration.ofMillis(500)).review("Java", "Java"), "zamanında yanıt vermedi");

        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(5));
    }

    @Test
    void hangingModelLeavesTimeForSecondModel() {
        gemini.stall(PRIMARY, 200, 20_000);
        gemini.review(FALLBACK, 64, "Öneri");

        assertThat(reviewer(KEY, Duration.ofSeconds(3)).review("Java", "Java").score()).isEqualTo(64);
        assertThat(requestedModels()).containsExactly(PRIMARY, FALLBACK);
    }

    /** Ana model sürenin üçte ikisi dolmadan yanıt verirse yedeğe geçilmez. */
    @Test
    void slowButTimelyPrimaryModelIsUsed() {
        gemini.slowReview(PRIMARY, 1_200, 71, "Öneri");
        gemini.review(FALLBACK, 64, "Öneri");

        assertThat(reviewer(KEY, Duration.ofSeconds(3)).review("Java", "Java").score()).isEqualTo(71);
        assertThat(requestedModels()).containsExactly(PRIMARY);
    }

    @Test
    void timeoutIsSharedByBothModels() {
        gemini.stall(PRIMARY, 503, 1_500);
        gemini.stall(FALLBACK, 200, 20_000);
        long start = System.nanoTime();

        assertUnavailable(reviewer(KEY, Duration.ofSeconds(3)).review("Java", "Java"), "zamanında yanıt vermedi");

        // Yedek model kendi süresini baştan alsaydı toplam en az 4,5 saniye olurdu.
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofMillis(4_300));
        assertThat(requestedModels()).containsExactly(PRIMARY, FALLBACK);
    }

    /** Kesilen istek istisna fırlatmaz; kesilme bayrağı çağırana geri bırakılır. */
    @Test
    void interruptedRequestKeepsInterruptFlag() {
        // Yanıt gecikir; yanıt hazır olsaydı bekleme kesilme bayrağına bakmadan dönebilirdi.
        gemini.stall(PRIMARY, 200, 20_000);
        Thread.currentThread().interrupt();
        AiReview review;
        boolean stillInterrupted;
        try {
            review = reviewer.review("Java", "Java");
        } finally {
            stillInterrupted = Thread.interrupted();
        }

        assertUnavailable(review, "kesildi");
        assertThat(stillInterrupted).isTrue();
    }

    @Test
    void unreachableServerIsReported(CapturedOutput output) {
        gemini.close();

        assertUnavailable(reviewer.review("Java", "Java"), "bağlanılamadı");
        // Asıl neden logda doğrudan görünmeli, başka bir istisnaya sarılmış olarak değil.
        assertThat(output).contains("Gemini'ye bağlanılamadı: java.net.ConnectException");
    }

    @Test
    void malformedKeyIsNeitherThrownNorLeaked(CapturedOutput output) {
        AiReview review = reviewer("gizli\nanahtar", Duration.ofSeconds(10)).review("Java", "Java");

        assertUnavailable(review, "bağlanılamadı");
        assertThat(review.unavailableReason()).doesNotContain("gizli");
        assertThat(output).doesNotContain("gizli");
    }

    static Stream<String> unusableResponses() {
        return Stream.of(
                "",
                "<html>",
                "{}",
                "{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}",
                "{\"candidates\":[]}",
                envelope("STOP"),
                envelope("STOP", "Merhaba, puan 70"),
                envelope("STOP", "[]"),
                envelope("MAX_TOKENS", answer(70, "Öneri")),
                envelope("SAFETY", answer(70, "Öneri")),
                envelope("STOP", answer(-1, "Öneri")),
                envelope("STOP", answer(101, "Öneri")),
                envelope("STOP", answer(70)),
                envelope("STOP", answer(70, "  ")),
                envelope("STOP", "{\"score\":70}"),
                envelope("STOP", "{\"score\":\"70\",\"suggestions\":[\"Öneri\"]}"),
                envelope("STOP", "{\"score\":70.5,\"suggestions\":[\"Öneri\"]}"),
                envelope("STOP", "{\"score\":99999999999,\"suggestions\":[\"Öneri\"]}"),
                envelope("STOP", "{\"suggestions\":[\"Öneri\"]}"));
    }

    @ParameterizedTest
    @MethodSource("unusableResponses")
    void unusableResponseIsReported(String body, CapturedOutput output) {
        gemini.respond(PRIMARY, 200, body);

        assertUnavailable(reviewer.review("Java", "Java"), "geçerli bir yanıt alınamadı");
        assertThat(output).doesNotContain("Merhaba");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 100})
    void boundaryScoresAreAccepted(int score) {
        gemini.review(PRIMARY, score, "Öneri");

        assertThat(reviewer.review("Java", "Java").score()).isEqualTo(score);
    }

    @Test
    void splitAnswerIsJoinedAndThoughtsAreSkipped() {
        gemini.respond(PRIMARY, 200, """
                {"candidates":[{"finishReason":"STOP","content":{"parts":[
                  {"thought":true,"text":"Düşünüyorum..."},
                  {"text":"{\\"score\\":70,"},
                  {"text":"\\"suggestions\\":[\\"Öneri\\"]}"}]}}]}""");

        AiReview review = reviewer.review("Java", "Java");

        assertThat(review.score()).isEqualTo(70);
        assertThat(review.suggestions()).containsExactly("Öneri");
    }

    @Test
    void suggestionsAreSingleLineAndLimited() {
        gemini.review(PRIMARY, 70, " Bir\n iki ", "", "2", "3", "4", "5", "6");

        assertThat(reviewer.review("Java", "Java").suggestions()).containsExactly("Bir iki", "2", "3", "4", "5");
    }
}
