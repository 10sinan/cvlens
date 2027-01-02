package com.cvlens.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Bir CV / iş ilanı karşılaştırmasının kalıcı kaydı.
 * Anahtar kelimeler ve yapay zekâ önerileri, sırası korunarak kendi tablolarında saklanır.
 */
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "analysis_record")
public class AnalysisRecord {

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

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "analysis_missing_keywords", joinColumns = @JoinColumn(name = "analysis_id"))
    @OrderColumn(name = "position")
    @Lob
    @Column(name = "text", nullable = false)
    private List<String> missingKeywords = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "analysis_matched_keywords", joinColumns = @JoinColumn(name = "analysis_id"))
    @OrderColumn(name = "position")
    @Lob
    @Column(name = "text", nullable = false)
    private List<String> matchedKeywords = new ArrayList<>();

    /** Gemini uygunluk puanı; değerlendirme istenmediyse veya alınamadıysa null. */
    private Integer aiScore;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "analysis_suggestions", joinColumns = @JoinColumn(name = "analysis_id"))
    @OrderColumn(name = "position")
    @Lob
    @Column(name = "text", nullable = false)
    private List<String> aiSuggestions = new ArrayList<>();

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
        this.matchedKeywords = new ArrayList<>(matchedKeywords);
        this.missingKeywords = new ArrayList<>(missingKeywords);
    }

    public void addAiReview(int score, List<String> suggestions) {
        this.aiScore = score;
        this.aiSuggestions = new ArrayList<>(suggestions);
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
        return List.copyOf(matchedKeywords);
    }

    public List<String> getMissingKeywordList() {
        return List.copyOf(missingKeywords);
    }

    public List<String> getAiSuggestionList() {
        return List.copyOf(aiSuggestions);
    }
}
