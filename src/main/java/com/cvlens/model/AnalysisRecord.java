package com.cvlens.model;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Bir CV / iş ilanı karşılaştırmasının kalıcı kaydı.
 * Anahtar kelimeler, virgülle ayrılmış metin olarak saklanır.
 */
@Entity
@Table(name = "analysis_record")
public class AnalysisRecord {

    private static final String KEYWORD_SEPARATOR = ",";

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

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public List<String> getMatchedKeywordList() {
        return split(matchedKeywords);
    }

    public List<String> getMissingKeywordList() {
        return split(missingKeywords);
    }

    private static List<String> split(String joined) {
        if (joined == null || joined.isBlank()) {
            return List.of();
        }
        return Arrays.asList(joined.split(KEYWORD_SEPARATOR));
    }
}
