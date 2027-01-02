package com.cvlens.model;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Bir CV / iş ilanı karşılaştırmasının kalıcı kaydı.
 * Anahtar kelimeler virgülle, yapay zekâ önerileri satır sonuyla ayrılmış metin olarak saklanır.
 */
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "analysis_record")
public class AnalysisRecord {

    private static final String KEYWORD_SEPARATOR = ",";
    /** Öneriler cümledir ve virgül içerebilir. */
    private static final String SUGGESTION_SEPARATOR = "\n";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Lob
    @Column(nullable = false)
    private String cvText;

    @Lob
    @Column(nullable = false)
    private String jobDescriptionText;

    @Column(nullable = false)
    private int matchScore;

    @Lob
    private String missingKeywords;

    @Lob
    private String matchedKeywords;

    /** Gemini uygunluk puanı; değerlendirme istenmediyse veya alınamadıysa null. */
    private Integer aiScore;

    @Lob
    private String aiSuggestions;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** Analizi yapan kullanıcının e-postası; geçmişi yalnızca o görür. */
    @CreatedBy
    @Column(updatable = false, length = 254)
    private String createdBy;

    protected AnalysisRecord() {
        // JPA için
    }

    public AnalysisRecord(String cvText, String jobDescriptionText, int matchScore,
                          List<String> matchedKeywords, List<String> missingKeywords) {
        this.cvText = cvText;
        this.jobDescriptionText = jobDescriptionText;
        this.matchScore = matchScore;
        this.matchedKeywords = String.join(KEYWORD_SEPARATOR, matchedKeywords);
        this.missingKeywords = String.join(KEYWORD_SEPARATOR, missingKeywords);
    }

    /** @param suggestions her biri tek satırlık öneriler */
    public void addAiReview(int score, List<String> suggestions) {
        this.aiScore = score;
        this.aiSuggestions = String.join(SUGGESTION_SEPARATOR, suggestions);
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public String getCvText() {
        return cvText;
    }

    public String getJobDescriptionText() {
        return jobDescriptionText;
    }

    public int getMatchScore() {
        return matchScore;
    }

    public String getMissingKeywords() {
        return missingKeywords;
    }

    public String getMatchedKeywords() {
        return matchedKeywords;
    }

    public Integer getAiScore() {
        return aiScore;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public List<String> getMatchedKeywordList() {
        return split(matchedKeywords, KEYWORD_SEPARATOR);
    }

    public List<String> getMissingKeywordList() {
        return split(missingKeywords, KEYWORD_SEPARATOR);
    }

    public List<String> getAiSuggestionList() {
        return split(aiSuggestions, SUGGESTION_SEPARATOR);
    }

    private static List<String> split(String joined, String separator) {
        if (joined == null || joined.isBlank()) {
            return List.of();
        }
        return Arrays.asList(joined.split(separator));
    }
}
