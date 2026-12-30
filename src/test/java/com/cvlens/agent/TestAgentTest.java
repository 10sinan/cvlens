package com.cvlens.agent;

import static com.cvlens.support.FakeGemini.FALLBACK;
import static com.cvlens.support.FakeGemini.PRIMARY;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.cvlens.support.FakeGemini;

/** Ajanın akışı: planla, çalıştır, değerlendir, raporla. Gemini sahte sunucudur, tarayıcı yerine sabit gözlem verilir. */
class TestAgentTest {

    private static final String SCENARIO = """
            {"title":"Kısmi | uyum","requirementId":"G1","cvText":"Java","jobText":"Java Docker","useAi":false,"expected":"RESULT"}""";
    private static final String PLAN = "{\"gaps\":[\"Uzun metin\"],\"scenarios\":["
            + String.join(",", SCENARIO, SCENARIO, SCENARIO) + "]}";
    private static final String ANALYSIS = """
            {"summary":"Uygulama kararlı.","findings":["S1: olası neden yok"]}""";
    private static final Observation GOOD =
            new Observation(null, null, 50, List.of("java"), List.of("docker"), false, false, 1, "WARN örnek log");

    private final FakeGemini gemini = new FakeGemini();

    @AfterEach
    void stop() {
        gemini.close();
    }

    private AgentRun run(Observation observation) {
        return run("anahtar", observation);
    }

    private AgentRun run(String key, Observation observation) {
        AgentModel model = new AgentModel(key, gemini.baseUrl(), List.of(PRIMARY, FALLBACK), Duration.ofSeconds(2));
        return new TestAgent(model, scenario -> observation).run("G1: uyum yüzdesi", List.of("emptyCvShowsError"));
    }

    private void answers(String model, String... texts) {
        for (String text : texts) {
            gemini.enqueue(model, 200, FakeGemini.envelope("STOP", text));
        }
    }

    @Test
    void modelPlansScenariosAndInterpretsResults() {
        answers(PRIMARY, PLAN, ANALYSIS);

        AgentRun run = run(GOOD);

        assertThat(run.plannedByAi()).isTrue();
        assertThat(run.hasViolations()).isFalse();
        assertThat(run.results()).hasSize(3);
        assertThat(gemini.requests()).hasSize(2);
        assertThat(gemini.requests().get(0).body()).contains("uyum yüzdesi").contains("emptyCvShowsError");
        assertThat(gemini.requests().get(1).body()).contains("WARN örnek log");
        assertThat(run.toMarkdown()).contains("Uygulama kararlı.").contains("S1: olası neden yok").contains("Uzun metin")
                .contains("Kısmi \\| uyum").contains(PRIMARY).doesNotContain("AI kullanılamadı");
    }

    @Test
    void realViolationIsReportedEvenIfModelSaysEverythingIsFine() {
        answers(PRIMARY, PLAN, ANALYSIS);

        AgentRun run = run(Observation.crashed("HTTP 500", 0, ""));

        assertThat(run.hasViolations()).isTrue();
        assertThat(run.toMarkdown()).contains("❌").contains("HTTP 500");
    }

    @Test
    void unmetExpectationOfModelIsOnlySuspicious() {
        answers(PRIMARY, PLAN.replace("RESULT", "ERROR"), ANALYSIS);

        AgentRun run = run(GOOD);

        assertThat(run.hasViolations()).isFalse();
        assertThat(run.toMarkdown()).contains("⚠️ Şüpheli");
    }

    @Test
    void secondModelIsUsedWhenFirstIsBusy() {
        gemini.respond(PRIMARY, 429, "{}");
        answers(FALLBACK, PLAN, ANALYSIS);

        AgentRun run = run(GOOD);

        assertThat(run.plannedByAi()).isTrue();
        assertThat(run.toMarkdown()).contains(FALLBACK);
    }

    @Test
    void secondModelIsUsedWhenFirstHangs() {
        gemini.stall(PRIMARY, 200, 10_000);
        answers(FALLBACK, PLAN, ANALYSIS);

        assertThat(run(GOOD).plannedByAi()).isTrue();
    }

    @Test
    void baselineScenariosRunWhenQuotaIsExhausted() {
        gemini.respond(PRIMARY, 429, "{}");
        gemini.respond(FALLBACK, 429, "{}");

        AgentRun run = run(GOOD);

        assertThat(run.plannedByAi()).isFalse();
        assertThat(run.results()).hasSameSizeAs(ScenarioPlan.baseline().scenarios());
        assertThat(run.toMarkdown()).contains("AI kullanılamadı").contains("HTTP 429");
        assertThat(gemini.requests()).as("kota doluyken ikinci çağrı denenmez").hasSize(2);
    }

    @Test
    void baselineScenariosRunWhenPlanIsUnusable() {
        answers(PRIMARY, "{}", ANALYSIS);

        AgentRun run = run(GOOD);

        assertThat(run.plannedByAi()).isFalse();
        assertThat(run.results()).isNotEmpty();
    }

    @Test
    void missingInterpretationDoesNotLoseResults() {
        answers(PRIMARY, PLAN, "bozuk");

        AgentRun run = run(GOOD);

        assertThat(run.plannedByAi()).isTrue();
        assertThat(run.results()).hasSize(3);
        assertThat(run.toMarkdown()).contains("yorumu alınamadı");
    }

    @Test
    void withoutKeyNothingIsSent() {
        assertThat(run(" ", GOOD).plannedByAi()).isFalse();
        assertThat(gemini.requests()).isEmpty();
    }

    @Test
    void malformedKeyIsNotLeakedToReport() {
        assertThat(run("gizli\nanahtar", GOOD).toMarkdown()).contains("AI kullanılamadı").doesNotContain("gizli");
    }
}
