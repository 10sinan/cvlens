package com.cvlens.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Gemini yanıtı beklenirken veritabanı işleminin (ve bağlantısının) açık tutulmadığını doğrular. */
@Tag("integration")
@SpringBootTest
class AnalysisServiceTransactionTest {

    @Autowired
    private AnalysisService analysisService;

    @MockitoBean
    private GeminiReviewer geminiReviewer;

    @Test
    void noTransactionIsOpenWhileWaitingForGemini() {
        AtomicReference<Boolean> transactionOpen = new AtomicReference<>();
        when(geminiReviewer.review(anyString(), anyString())).thenAnswer(inv -> {
            transactionOpen.set(TransactionSynchronizationManager.isActualTransactionActive());
            return AiReview.completed(80, List.of("Öneri"));
        });

        AnalysisOutcome outcome = analysisService.analyze("Java", "Java Docker", true);

        assertThat(transactionOpen.get()).isFalse();
        assertThat(outcome.record().getId()).isNotNull();
    }
}
