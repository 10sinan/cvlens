package com.cvlens.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import com.cvlens.model.AnalysisRecord;
import com.cvlens.repository.AnalysisRepository;
import com.cvlens.support.FakeJobSite;

/**
 * Formdan ilan linki verme akışı: link -> sahte ilan sitesi -> metin -> puanlama -> H2.
 */
@Tag("integration")
@SpringBootTest(properties = "cvlens.job-fetch.allow-loopback=true")
@AutoConfigureMockMvc
@WithMockUser
class JobLinkIntegrationTest {

    private static final String CV = "Java ve Spring Boot geliştiricisiyim.";
    private static final String JOB = "Java, Spring, Docker, Kubernetes";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AnalysisRepository repository;

    private FakeJobSite site;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        site = new FakeJobSite();
    }

    @AfterEach
    void stopSite() {
        site.close();
    }

    @Test
    void linkedJobIsScoredPersistedAndShown() throws Exception {
        String url = site.page("/ilan", "<nav>Menü</nav><p>" + JOB + "</p>");

        mockMvc.perform(multipart("/analyze").param("cvText", CV).param("jobUrl", url))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"match-score\">50<")))
                .andExpect(content().string(containsString("id=\"job-url-info\"")))
                .andExpect(model().attribute("jobSourceUrl", url))
                .andExpect(model().attribute("jobDescriptionText", JOB))
                // Link kalsaydı, kutuda düzeltilen metin bir sonraki gönderimde ezilirdi.
                .andExpect(model().attribute("jobUrl", ""));

        AnalysisRecord saved = repository.findAll().getFirst();
        assertThat(saved.getJobDescriptionText()).isEqualTo(JOB);
        assertThat(saved.getMissingKeywordList()).containsExactly("docker", "kubernetes");
    }

    @Test
    void linkWinsOverPastedText() throws Exception {
        String url = site.page("/ilan", "<p>" + JOB + "</p>");

        mockMvc.perform(multipart("/analyze").param("cvText", CV)
                        .param("jobDescriptionText", "Python").param("jobUrl", url))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"match-score\">50<")));

        assertThat(repository.findAll().getFirst().getJobDescriptionText()).isEqualTo(JOB);
    }

    @Test
    void blankLinkFallsBackToPastedText() throws Exception {
        // Tarayıcı, doldurulmayan link alanını boş metin olarak gönderir.
        mockMvc.perform(multipart("/analyze").param("cvText", CV)
                        .param("jobDescriptionText", JOB).param("jobUrl", " "))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"match-score\">50<")))
                .andExpect(content().string(not(containsString("id=\"job-url-info\""))));

        assertThat(site.requestCount()).isZero();
    }

    @Test
    void failedLinkKeepsTextsClearsLinkAndSavesNothing() throws Exception {
        String url = site.respond("/ilan", 403, "text/html", new byte[0]);

        mockMvc.perform(multipart("/analyze").param("cvText", CV)
                        .param("jobDescriptionText", JOB).param("jobUrl", url))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("id=\"error-message\"")))
                .andExpect(content().string(containsString("yapıştırmayı deneyin")))
                .andExpect(content().string(not(containsString("id=\"job-url-info\""))))
                .andExpect(model().attribute("cvText", CV))
                .andExpect(model().attribute("jobDescriptionText", JOB))
                .andExpect(model().attribute("jobUrl", ""));

        assertThat(repository.count()).isZero();
    }

    @Test
    void malformedLinkReturnsBadRequest() throws Exception {
        mockMvc.perform(multipart("/analyze").param("cvText", CV).param("jobUrl", "ornek.com/ilan"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("İlan linki geçersiz")));
    }

    @Test
    void invalidPdfKeepsUntriedLink() throws Exception {
        String url = site.page("/ilan", "<p>" + JOB + "</p>");
        MockMultipartFile notPdf = new MockMultipartFile("cvFile", "cv.pdf", "application/pdf",
                "düz metin".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/analyze").file(notPdf).param("jobUrl", url))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("value=\"" + url + "\"")));

        assertThat(site.requestCount()).isZero();
    }
}
