package com.cvlens.service;

import org.springframework.stereotype.Service;

import com.cvlens.model.AnalysisRecord;

/**
 * Bir analizi uçtan uca yürütür: kelime puanı, istenirse Gemini değerlendirmesi, kayıt.
 *
 * <p>Gemini'den yanıt alınamazsa analiz başarısız olmaz; kelime puanıyla kaydedilir ve neden bildirilir.
 * Metot bilerek {@code @Transactional} değildir: Gemini beklenirken veritabanı bağlantısı tutulmaz.
 */
@Service
public class AnalysisService {

    private final ScoringService scoringService;
    private final GeminiReviewer geminiReviewer;

    public AnalysisService(ScoringService scoringService, GeminiReviewer geminiReviewer) {
        this.scoringService = scoringService;
        this.geminiReviewer = geminiReviewer;
    }

    /**
     * @param useAi kullanıcı metinlerin Gemini'ye gönderilmesini kabul ettiyse true
     * @throws IllegalArgumentException metinlerden biri null/boşsa veya ilanda anahtar kelime yoksa
     */
    public AnalysisOutcome analyze(String cvText, String jobDescriptionText, boolean useAi) {
        if (!useAi) {
            return new AnalysisOutcome(scoringService.analyzeAndSave(cvText, jobDescriptionText), null);
        }
        // Önce kelime puanı: geçersiz girdi burada elenir, Gemini kotası boşa harcanmaz.
        ScoreResult keywords = scoringService.score(cvText, jobDescriptionText);
        AiReview review = geminiReviewer.review(cvText, jobDescriptionText);
        AnalysisRecord saved = scoringService.save(cvText, jobDescriptionText, keywords, review);
        return new AnalysisOutcome(saved, review.unavailableReason());
    }
}
