package com.cvlens.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.cvlens.model.AnalysisRecord;
import com.cvlens.repository.AnalysisRepository;

class AnalysisServiceTest {

    private AnalysisRepository repository;
    private GeminiReviewer geminiReviewer;
    private AnalysisService service;

    @BeforeEach
    void setUp() {
        repository = mock(AnalysisRepository.class);
        when(repository.save(any(AnalysisRecord.class))).thenAnswer(inv -> inv.getArgument(0));
        geminiReviewer = mock(GeminiReviewer.class);
        service = new AnalysisService(new ScoringService(repository, new SkillCatalog()), geminiReviewer);
    }

    @Test
    void withoutConsentNothingIsSentToGemini() {
        AnalysisOutcome outcome = service.analyze("Java", "Java Docker", false);

        verifyNoInteractions(geminiReviewer);
        verify(repository).save(outcome.record());
        assertThat(outcome.record().getMatchScore()).isEqualTo(50);
        assertThat(outcome.record().getAiScore()).isNull();
        assertThat(outcome.aiNotice()).isNull();
    }

    @Test
    void aiReviewIsSavedNextToKeywordScore() {
        when(geminiReviewer.review("Java", "Java Docker"))
                .thenReturn(AiReview.completed(80, List.of("Docker, varsa, ekleyin.", "Özet yazın.")));

        AnalysisOutcome outcome = service.analyze("Java", "Java Docker", true);

        verify(repository).save(outcome.record());
        assertThat(outcome.record().getMatchScore()).isEqualTo(50);
        assertThat(outcome.record().getAiScore()).isEqualTo(80);
        assertThat(outcome.record().getAiSuggestionList()).containsExactly("Docker, varsa, ekleyin.", "Özet yazın.");
        assertThat(outcome.aiNotice()).isNull();
    }

    @Test
    void unavailableAiFallsBackToKeywordScore() {
        when(geminiReviewer.review("Java", "Java Docker")).thenReturn(AiReview.unavailable("Kota doldu."));

        AnalysisOutcome outcome = service.analyze("Java", "Java Docker", true);

        verify(repository).save(outcome.record());
        assertThat(outcome.record().getMatchScore()).isEqualTo(50);
        assertThat(outcome.record().getAiScore()).isNull();
        assertThat(outcome.record().getAiSuggestionList()).isEmpty();
        assertThat(outcome.aiNotice()).isEqualTo("Kota doldu.");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void outcomeTellsWhichWordsWereScored(boolean useAi) {
        when(geminiReviewer.review(anyString(), anyString())).thenReturn(AiReview.unavailable("Kota doldu."));

        assertThat(service.analyze("Java", "Java Docker", useAi).generalWords()).isTrue();
        assertThat(service.analyze("Java", "Java Docker Kafka", useAi).generalWords()).isFalse();
    }

    @Test
    void invalidInputDoesNotSpendQuota() {
        assertThrows(IllegalArgumentException.class, () -> service.analyze(" ", "Java", true));
        assertThrows(IllegalArgumentException.class, () -> service.analyze("Java", "ve", true));

        verifyNoInteractions(geminiReviewer);
        verify(repository, never()).save(any());
    }
}
