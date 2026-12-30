package com.cvlens.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.extension.ExtendWith;
import org.openqa.selenium.TimeoutException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import com.cvlens.e2e.pages.HomePage;
import com.cvlens.e2e.support.AbstractE2ETest;
import com.cvlens.repository.AnalysisRepository;

/**
 * Yapay zekâ test ajanını çalışan uygulamaya karşı koşturur ve raporu {@code target/ai-agent/report.md}'ye yazar.
 * Gerçek Gemini'ye bağlanan tek testtir; bu yüzden yalnızca {@code AI_AGENT=true} iken (CI'daki ayrı iş) çalışır.
 */
@EnabledIfEnvironmentVariable(named = "AI_AGENT", matches = "true")
@ExtendWith(OutputCaptureExtension.class)
class AiAgentTest extends AbstractE2ETest {

    private static final Path REPORT = Path.of("target", "ai-agent", "report.md");

    @Autowired
    private AnalysisRepository analyses;

    @Test
    void applicationSurvivesAgentScenarios(CapturedOutput output) throws IOException {
        String key = env("GEMINI_API_KEY", "");
        if (System.getenv("CI") != null) {
            assertThat(key.isBlank()).as("CI'da GEMINI_API_KEY secret'ı eksik").isFalse();
        }
        AgentModel model = new AgentModel(key, "https://generativelanguage.googleapis.com",
                List.of(env("GEMINI_MODEL", "gemini-flash-latest"), "gemini-flash-lite-latest"), Duration.ofSeconds(90));

        AgentRun run = new TestAgent(model, scenario -> execute(scenario, output))
                .run(ProjectContext.requirements(), ProjectContext.e2eTestNames());

        // Rapor doğrulamadan önce yazılır: asıl gerekli olduğu an testin başarısız olduğu andır.
        Files.createDirectories(REPORT.getParent());
        Files.writeString(REPORT, run.toMarkdown());
        assertThat(run.hasViolations()).as(run.toMarkdown()).isFalse();
    }

    private Observation execute(Scenario scenario, CapturedOutput output) {
        long rowsBefore = analyses.count();
        int logStart = output.getAll().length();
        HomePage home = HomePage.open(driver, baseUrl());
        try {
            home.analyzeRaw(scenario.cvText(), scenario.jobText(), scenario.useAi());
        } catch (TimeoutException e) {
            String page = driver.getTitle() + " " + driver.getPageSource().replaceAll("<[^>]+>", " ");
            return Observation.crashed(page.substring(0, Math.min(300, page.length())),
                    analyses.count() - rowsBefore, logsSince(output, logStart));
        }
        boolean hasResult = home.hasResult();
        return new Observation(null,
                home.hasError() ? home.errorMessage() : null,
                hasResult ? Integer.valueOf(home.matchScore()) : null,
                hasResult ? home.matchedKeywords() : List.of(),
                hasResult ? home.missingKeywords() : List.of(),
                hasResult && home.hasGeneralMatchNote(),
                home.hasAiNotice(),
                analyses.count() - rowsBefore,
                logsSince(output, logStart));
    }

    private static String logsSince(CapturedOutput output, int start) {
        return output.getAll().substring(start).lines()
                .filter(line -> line.contains(" WARN ") || line.contains(" ERROR ") || line.contains("Exception"))
                .limit(20)
                .collect(Collectors.joining("\n"));
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
