package com.cvlens.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import com.cvlens.model.AnalysisRecord;
import com.cvlens.repository.AnalysisRepository;
import com.cvlens.service.ScoringService;

/**
 * Controller -> Service -> Repository -> H2 akışını gerçek Spring context ile doğrular.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
class AnalysisIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ScoringService scoringService;

    @Autowired
    private AnalysisRepository repository;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    @Test
    void postAnalyzePersistsRecordAndRendersResult() throws Exception {
        mockMvc.perform(post("/analyze")
                        .param("cvText", "Java ve Spring Boot geliştiricisiyim.")
                        .param("jobDescriptionText", "Java, Spring, Docker, Kubernetes"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(content().string(containsString("id=\"result-card\"")))
                .andExpect(content().string(containsString("id=\"match-score\">50<")))
                .andExpect(content().string(not(containsString("id=\"general-match-note\""))));

        List<AnalysisRecord> records = repository.findAll();
        assertThat(records).hasSize(1);
        AnalysisRecord saved = records.getFirst();
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getMatchScore()).isEqualTo(50);
        assertThat(saved.getMatchedKeywordList()).containsExactly("java", "spring");
        assertThat(saved.getMissingKeywordList()).containsExactly("docker", "kubernetes");
        assertThat(saved.getCvText()).isEqualTo("Java ve Spring Boot geliştiricisiyim.");
    }

    @Test
    void serviceSavesAndReadsBackHistoryNewestFirst() {
        AnalysisRecord first = scoringService.analyzeAndSave("Java", "Java Spring");
        AnalysisRecord second = scoringService.analyzeAndSave("Python", "Java Spring");

        AnalysisRecord reloaded = repository.findById(first.getId()).orElseThrow();
        assertThat(reloaded.getMatchScore()).isEqualTo(50);
        assertThat(reloaded.getJobDescriptionText()).isEqualTo("Java Spring");

        assertThat(scoringService.findHistory("user"))
                .extracting(AnalysisRecord::getId)
                .containsExactly(second.getId(), first.getId());
    }

    @Test
    void invalidInputReturnsBadRequestAndSavesNothing() throws Exception {
        mockMvc.perform(post("/analyze")
                        .param("cvText", "   ")
                        .param("jobDescriptionText", "Java"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("id=\"error-message\"")));

        assertThat(repository.count()).isZero();
    }

    @Test
    void postingWithoutEnoughSkillsShowsGeneralMatchNote() throws Exception {
        mockMvc.perform(post("/analyze")
                        .param("cvText", "Muhasebe ve bordro deneyimim var.")
                        .param("jobDescriptionText", "Muhasebe, bordro, vergi, denetim"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"match-score\">50<")))
                .andExpect(content().string(containsString("id=\"general-match-note\"")));
    }

    @Test
    void homePageListsHistory() throws Exception {
        scoringService.analyzeAndSave("Java", "Java Docker");

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"cv-text\"")))
                .andExpect(content().string(containsString("id=\"job-text\"")))
                .andExpect(content().string(containsString("id=\"analyze-button\"")))
                .andExpect(content().string(containsString("id=\"history-table\"")))
                .andExpect(content().string(containsString("50%")));
    }
}
