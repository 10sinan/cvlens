package com.cvlens.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.cvlens.e2e.pages.HomePage;
import com.cvlens.e2e.support.AbstractE2ETest;

/**
 * Analiz akışının uçtan uca senaryoları. Sayfa ile etkileşim {@link HomePage} Page Object'i üzerinden yapılır.
 */
class AnalysisE2ETest extends AbstractE2ETest {

    private HomePage home;

    @BeforeEach
    void openHomePage() {
        home = HomePage.open(driver, baseUrl());
    }

    @Test
    void analyzeShowsScoreAndKeywords() {
        home.analyze("Java ve Spring Boot geliştiricisiyim.", "Java, Spring, Docker, Kubernetes");

        assertThat(home.matchScore()).isEqualTo("50");
        assertThat(home.matchedKeywords()).containsExactly("java", "spring");
        assertThat(home.missingKeywords()).containsExactly("docker", "kubernetes");
        assertThat(home.hasGeneralMatchNote()).isFalse();
    }

    @Test
    void ordinaryWordsAreNotListedAsMissing() {
        home.analyze("Dinamik ekiplerde Java ve Spring Boot ile çalıştım.",
                "Dinamik ekibimize Java, Spring Boot, Docker ve k8s bilen arkadaşlar arıyoruz.");

        assertThat(home.matchScore()).isEqualTo("50");
        assertThat(home.matchedKeywords()).containsExactly("java", "spring boot");
        assertThat(home.missingKeywords()).containsExactly("docker", "kubernetes");
    }

    @Test
    void postingWithoutEnoughSkillsShowsGeneralMatchNote() {
        home.analyze("Muhasebe, bordro", "Muhasebe, bordro, vergi, denetim");

        assertThat(home.matchScore()).isEqualTo("50");
        assertThat(home.hasGeneralMatchNote()).isTrue();
    }

    @Test
    void analysisAppearsInHistory() {
        assertThat(home.isHistoryEmpty()).isTrue();

        home.analyze("Java", "Java Docker");

        assertThat(home.historyScores()).containsExactly("50%");
    }

    @Test
    void emptyCvShowsError() {
        home.analyze("", "Java");

        assertThat(home.errorMessage()).isNotBlank();
        assertThat(home.hasResult()).isFalse();
    }
}
