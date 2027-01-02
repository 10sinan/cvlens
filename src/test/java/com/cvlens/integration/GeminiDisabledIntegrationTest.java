package com.cvlens.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/** Anahtar yokken uygulamanın çalıştığını ve testlerin gerçek Gemini'ye bağlanamadığını doğrular. */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
class GeminiDisabledIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Value("${cvlens.gemini.api-key}")
    private String apiKey;

    @Value("${cvlens.gemini.base-url}")
    private String baseUrl;

    @Test
    void testsNeverPointToRealGemini() {
        assertThat(apiKey).isEmpty();
        assertThat(baseUrl).startsWith("http://127.0.0.1");
    }

    @Test
    void missingKeyStillGivesKeywordScore() throws Exception {
        mockMvc.perform(multipart("/analyze").param("cvText", "Java")
                        .param("jobDescriptionText", "Java Docker").param("useAi", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"match-score\">50<")))
                .andExpect(content().string(containsString("anahtarı tanımlı değil")));
    }
}
