package com.cvlens.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.util.ReflectionTestUtils;

import com.cvlens.model.AnalysisRecord;

/** Veri katmanı: kayıtların H2'ye yazılıp geri okunması ve geçmişin sıralaması. */
@Tag("integration")
@DataJpaTest
class AnalysisRepositoryTest {

    private static final LocalDateTime NOON = LocalDateTime.of(2026, 12, 24, 12, 0);

    private static final String OWNER = "aday@example.com";

    @Autowired
    private AnalysisRepository repository;

    @Test
    void savedRecordIsReadBackWithKeywordsAndAiReview() {
        AnalysisRecord record = new AnalysisRecord("Java Spring", "Java Docker", 50, List.of("java"), List.of("docker"));
        record.addAiReview(72, List.of("Docker deneyimini ekleyin, örn. bir proje.", "Özeti kısaltın."));

        AnalysisRecord saved = repository.saveAndFlush(record);
        AnalysisRecord reloaded = repository.findById(saved.getId()).orElseThrow();

        assertThat(reloaded.getMatchScore()).isEqualTo(50);
        assertThat(reloaded.getMatchedKeywordList()).containsExactly("java");
        assertThat(reloaded.getMissingKeywordList()).containsExactly("docker");
        assertThat(reloaded.getAiScore()).isEqualTo(72);
        // Öneriler virgül içerse de bölünmez.
        assertThat(reloaded.getAiSuggestionList())
                .containsExactly("Docker deneyimini ekleyin, örn. bir proje.", "Özeti kısaltın.");
        assertThat(reloaded.getCreatedAt()).isNotNull();
    }

    @Test
    void historyIsNewestFirst() {
        AnalysisRecord middle = save(NOON);
        AnalysisRecord oldest = save(NOON.minusDays(1));
        AnalysisRecord newest = save(NOON.plusHours(1));

        assertThat(repository.findAllByCreatedByOrderByCreatedAtDescIdDesc(OWNER))
                .extracting(AnalysisRecord::getId)
                .containsExactly(newest.getId(), middle.getId(), oldest.getId());
    }

    @Test
    void recordsWithSameTimestampAreOrderedByNewestId() {
        AnalysisRecord first = save(NOON);
        AnalysisRecord second = save(NOON);

        assertThat(repository.findAllByCreatedByOrderByCreatedAtDescIdDesc(OWNER))
                .extracting(AnalysisRecord::getId)
                .containsExactly(second.getId(), first.getId());
    }

    @Test
    void historyOfOtherUsersIsNotReturned() {
        save(NOON);

        assertThat(repository.findAllByCreatedByOrderByCreatedAtDescIdDesc("baska@example.com")).isEmpty();
    }

    private AnalysisRecord save(LocalDateTime createdAt) {
        AnalysisRecord record = new AnalysisRecord("Java", "Java", 100, List.of("java"), List.of());
        // @PrePersist yalnızca boş zamanı doldurur; sıralamayı denetlemek için zaman elle verilir.
        ReflectionTestUtils.setField(record, "createdAt", createdAt);
        ReflectionTestUtils.setField(record, "createdBy", OWNER);
        return repository.saveAndFlush(record);
    }
}
