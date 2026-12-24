package com.cvlens.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.cvlens.model.AnalysisRecord;
import com.cvlens.repository.AnalysisRepository;

class ScoringServiceTest {

    private AnalysisRepository repository;
    private ScoringService service;

    @BeforeEach
    void setUp() {
        repository = mock(AnalysisRepository.class);
        service = new ScoringService(repository);
    }

    @Test
    void normalMatchReturnsPartialScoreAndSplitsKeywords() {
        ScoreResult result = service.score(
                "Java ve Spring Boot ile 3 yıl backend geliştirdim.",
                "Aranan: Java, Spring, Docker, Kubernetes.");

        // İlan anahtar kelimeleri: java, spring, docker, kubernetes -> 2/4 eşleşme
        assertEquals(50, result.matchScore());
        assertThat(result.matchedKeywords()).containsExactly("java", "spring");
        assertThat(result.missingKeywords()).containsExactly("docker", "kubernetes");
    }

    @ParameterizedTest(name = "[{index}] beklenen %{2}")
    @CsvSource(delimiter = '|', textBlock = """
            Java Spring Docker uzmanıyım        | java, spring, docker          | 100
            JAVA; spring!! (Docker)             | Java Spring Docker            | 100
            Python Django Flask                 | Java Spring Docker            | 0
            Java Python                         | Java Spring Docker            | 33
            Java Spring                         | Java Spring Docker            | 67
            C++ ve C# biliyorum                 | C++, C#, Rust                 | 67
            """)
    void scoreIsComputedFromKeywordIntersection(String cv, String job, int expectedScore) {
        assertEquals(expectedScore, service.score(cv, job).matchScore());
    }

    @Test
    void fullMatchHasNoMissingKeywords() {
        ScoreResult result = service.score("Kotlin, Gradle ve PostgreSQL", "kotlin gradle postgresql");

        assertEquals(100, result.matchScore());
        assertThat(result.missingKeywords()).isEmpty();
    }

    @Test
    void zeroMatchHasNoMatchedKeywords() {
        ScoreResult result = service.score("Grafik tasarım ve Photoshop", "Java Spring Hibernate");

        assertEquals(0, result.matchScore());
        assertThat(result.matchedKeywords()).isEmpty();
        assertThat(result.missingKeywords()).containsExactly("java", "spring", "hibernate");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\n\t"})
    void blankOrNullCvThrows(String cv) {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.score(cv, "Java Spring"));
        assertThat(ex.getMessage()).isEqualTo("CV metni boş olamaz.");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\n\t"})
    void blankOrNullJobDescriptionThrows(String job) {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.score("Java Spring", job));
        // "İlanda anahtar kelime yok" hatası da "İş ilanı" içerir; boş metin kendi mesajıyla reddedilmeli.
        assertThat(ex.getMessage()).isEqualTo("İş ilanı metni boş olamaz.");
    }

    @Test
    void jobDescriptionWithOnlyStopWordsThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> service.score("Java", "ve ile the and for bir"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ve", "ile", "için", "bir", "the", "and", "of", "with"})
    void stopWordsAreRemoved(String stopWord) {
        assertThat(service.extractKeywords("Java " + stopWord + " Spring"))
                .containsExactly("java", "spring");
    }

    @Test
    void singleCharacterWordsAreRemoved() {
        assertThat(service.extractKeywords("x Java y 5 Go")).containsExactly("java", "go");
    }

    @Test
    void keywordsAreLowercasedDeduplicatedAndStrippedOfPunctuation() {
        assertThat(service.extractKeywords("JAVA, Java; java! (Spring.) İstanbul"))
                .containsExactly("java", "spring", "istanbul");
    }

    @Test
    void stopWordsDoNotAffectScore() {
        ScoreResult withStopWords = service.score("Java", "Java ve Spring ile ve the and");
        ScoreResult withoutStopWords = service.score("Java", "Java Spring");

        assertEquals(withoutStopWords, withStopWords);
        assertEquals(50, withStopWords.matchScore());
    }

    @Test
    void analyzeAndSavePersistsResult() {
        when(repository.save(any(AnalysisRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        AnalysisRecord saved = service.analyzeAndSave("Java Spring", "Java Docker");

        verify(repository).save(saved);
        assertEquals(50, saved.getMatchScore());
        assertEquals(List.of("java"), saved.getMatchedKeywordList());
        assertEquals(List.of("docker"), saved.getMissingKeywordList());
    }

    @Test
    void historyComesFromRepositoryNewestFirst() {
        AnalysisRecord newest = mock(AnalysisRecord.class);
        AnalysisRecord oldest = mock(AnalysisRecord.class);
        when(repository.findAllByOrderByCreatedAtDescIdDesc()).thenReturn(List.of(newest, oldest));

        assertThat(service.findHistory()).containsExactly(newest, oldest);
    }

    @Test
    void analyzeAndSaveDoesNotPersistInvalidInput() {
        assertThrows(IllegalArgumentException.class, () -> service.analyzeAndSave(null, "Java"));
        verify(repository, never()).save(any());
    }
}
