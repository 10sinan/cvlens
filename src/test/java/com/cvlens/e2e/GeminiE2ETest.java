package com.cvlens.e2e;

import static com.cvlens.support.FakeGemini.FALLBACK;
import static com.cvlens.support.FakeGemini.PRIMARY;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.cvlens.e2e.pages.HomePage;
import com.cvlens.e2e.support.AbstractE2ETest;
import com.cvlens.support.FakeGemini;

/**
 * Tarayıcıdan yapay zekâ değerlendirmesi isteme senaryoları; Gemini yerel bir sahte sunucudur.
 */
class GeminiE2ETest extends AbstractE2ETest {

    private static final String CV = "Java ve Spring Boot geliştiricisiyim.";
    private static final String JOB = "Java, Spring, Docker, Kubernetes";
    private static final FakeGemini GEMINI = new FakeGemini();

    private HomePage home;

    @DynamicPropertySource
    static void useFakeGemini(DynamicPropertyRegistry registry) {
        registry.add("cvlens.gemini.api-key", () -> "test-anahtari");
        registry.add("cvlens.gemini.base-url", GEMINI::baseUrl);
        registry.add("cvlens.gemini.model", () -> PRIMARY);
        registry.add("cvlens.gemini.fallback-model", () -> FALLBACK);
    }

    @BeforeEach
    void openHomePage() {
        GEMINI.reset();
        home = HomePage.open(driver, baseUrl());
    }

    @AfterAll
    static void stopGemini() {
        GEMINI.close();
    }

    @Test
    void aiScoreAndSuggestionsAreShownWhenRequested() {
        GEMINI.review(PRIMARY, 72, "Docker deneyiminizi ekleyin.", "Kısa bir özet yazın.");
        assertThat(home.isAiSelected()).isFalse();

        home.analyzeWithAi(CV, JOB);

        assertThat(home.aiScore()).isEqualTo("72");
        assertThat(home.aiSuggestions()).containsExactly("Docker deneyiminizi ekleyin.", "Kısa bir özet yazın.");
        assertThat(home.matchScore()).isEqualTo("50");
        assertThat(home.historyAiScores()).containsExactly("72%");
        assertThat(home.isAiSelected()).isTrue();
    }

    @Test
    void keywordScoreIsShownWhenQuotaIsExhausted() {
        GEMINI.respond(PRIMARY, 429, "{}");
        GEMINI.respond(FALLBACK, 429, "{}");

        home.analyzeWithAi(CV, JOB);

        assertThat(home.aiNotice()).contains("kotası doldu").contains("Anahtar kelime puanı gösteriliyor");
        assertThat(home.matchScore()).isEqualTo("50");
        assertThat(home.historyAiScores()).containsExactly("—");
    }
}
