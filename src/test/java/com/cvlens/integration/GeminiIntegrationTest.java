package com.cvlens.integration;

import static com.cvlens.support.FakeGemini.FALLBACK;
import static com.cvlens.support.FakeGemini.PRIMARY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import com.cvlens.model.AnalysisRecord;
import com.cvlens.repository.AnalysisRepository;
import com.cvlens.support.FakeGemini;

/**
 * Yapay zekâ değerlendirmesi akışı: form -> sahte Gemini -> H2 -> sonuç sayfası.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
class GeminiIntegrationTest {

    private static final String CV = "Java ve Spring Boot geliştiricisiyim.";
    private static final String JOB = "Java, Spring, Docker, Kubernetes";
    private static final FakeGemini GEMINI = new FakeGemini();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AnalysisRepository repository;

    @DynamicPropertySource
    static void useFakeGemini(DynamicPropertyRegistry registry) {
        registry.add("cvlens.gemini.api-key", () -> "test-anahtari");
        registry.add("cvlens.gemini.base-url", GEMINI::baseUrl);
        registry.add("cvlens.gemini.model", () -> PRIMARY);
        registry.add("cvlens.gemini.fallback-model", () -> FALLBACK);
    }

    @BeforeEach
    void reset() {
        repository.deleteAll();
        GEMINI.reset();
    }

    @AfterAll
    static void stopGemini() {
        GEMINI.close();
    }

    @Test
    void reviewIsPersistedAndShownWithKeywordScore() throws Exception {
        String longSuggestion = "Uzun öneri ".repeat(100).strip();
        GEMINI.review(PRIMARY, 72, "Docker, varsa, ekleyin.", "<script>alert(1)</script>", longSuggestion);

        mockMvc.perform(multipart("/analyze").param("cvText", CV)
                        .param("jobDescriptionText", JOB).param("useAi", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"ai-score\">72<")))
                .andExpect(content().string(containsString("id=\"match-score\">50<")))
                .andExpect(content().string(containsString("<li>Docker, varsa, ekleyin.</li>")))
                // Model çıktısı da güvenilmeyen metindir, sayfada çalıştırılmamalı.
                .andExpect(content().string(containsString("&lt;script&gt;alert(1)")))
                .andExpect(content().string(containsString("history-ai-score\">72%<")))
                .andExpect(content().string(not(containsString("id=\"ai-notice\""))))
                .andExpect(model().attribute("useAi", true));

        AnalysisRecord saved = repository.findAll().getFirst();
        assertThat(saved.getMatchScore()).isEqualTo(50);
        assertThat(saved.getAiScore()).isEqualTo(72);
        assertThat(saved.getAiSuggestionList())
                .containsExactly("Docker, varsa, ekleyin.", "<script>alert(1)</script>", longSuggestion);
    }

    @Test
    void exhaustedQuotaFallsBackToKeywordScore() throws Exception {
        GEMINI.respond(PRIMARY, 429, "{}");
        GEMINI.respond(FALLBACK, 429, "{}");

        mockMvc.perform(multipart("/analyze").param("cvText", CV)
                        .param("jobDescriptionText", JOB).param("useAi", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"match-score\">50<")))
                .andExpect(content().string(containsString("id=\"ai-notice\"")))
                .andExpect(content().string(containsString("kotası doldu")))
                .andExpect(content().string(not(containsString("id=\"ai-score\""))));

        assertThat(repository.findAll()).singleElement()
                .satisfies(saved -> assertThat(saved.getAiScore()).isNull());
    }

    @Test
    void choiceIsKeptAfterValidationErrorWithoutCallingGemini() throws Exception {
        mockMvc.perform(multipart("/analyze").param("cvText", " ")
                        .param("jobDescriptionText", JOB).param("useAi", "true"))
                .andExpect(status().isBadRequest())
                .andExpect(model().attribute("useAi", true));

        assertThat(GEMINI.requests()).isEmpty();
    }

    @Test
    void uncheckedBoxSendsNothingToGemini() throws Exception {
        mockMvc.perform(multipart("/analyze").param("cvText", CV).param("jobDescriptionText", JOB))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"match-score\">50<")))
                .andExpect(content().string(not(containsString("id=\"ai-notice\""))))
                .andExpect(content().string(not(containsString("id=\"ai-score\""))));

        assertThat(GEMINI.requests()).isEmpty();
    }
}
