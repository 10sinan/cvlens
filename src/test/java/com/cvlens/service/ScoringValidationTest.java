package com.cvlens.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.cvlens.repository.AnalysisRepository;

/**
 * Geçerleme: puan, bir insanın aday sıralamasıyla aynı sırayı vermeli.
 *
 * <p>Kurgusal 3 ilan ve her birine 3 CV ({@code src/test/resources/validation}). Metinler beceri listesi görülmeden
 * yazıldı; ilgisiz adaylar ilanın sıradan ifadelerini ("takım çalışmasına yatkın") bilerek tekrar eder.
 * Test kırılırsa metinleri puana göre değiştirme.
 */
class ScoringValidationTest {

    private final ScoringService service = new ScoringService(mock(AnalysisRepository.class), new SkillCatalog());

    @ParameterizedTest
    @ValueSource(strings = {"java-backend", "frontend", "veri-muhendisi"})
    void betterCandidateGetsHigherScore(String job) throws IOException {
        int suitable = score(job, "uygun");
        int partial = score(job, "kismen");
        int unrelated = score(job, "ilgisiz");

        assertThat(suitable).as("uygun > kısmen").isGreaterThan(partial);
        assertThat(partial).as("kısmen > ilgisiz").isGreaterThan(unrelated);
    }

    private int score(String job, String candidate) throws IOException {
        ScoreResult result = service.score(read(job, candidate), read(job, "ilan"));
        assertThat(result.generalWords()).as("beceriler puanlandı").isFalse();
        return result.matchScore();
    }

    private static String read(String job, String name) throws IOException {
        try (InputStream in = ScoringValidationTest.class.getResourceAsStream("/validation/" + job + "/" + name + ".txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
