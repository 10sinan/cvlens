package com.cvlens.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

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
import com.cvlens.support.TestPdfs;

/**
 * Formdan PDF CV yükleme akışı: multipart istek -> PDF'ten metin -> puanlama -> H2.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
class PdfUploadIntegrationTest {

    private static final String JOB = "Java, Spring, Docker, Kubernetes";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AnalysisRepository repository;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    @Test
    void uploadedPdfIsScoredAndPersisted() throws Exception {
        MockMultipartFile cv = pdf("cv.pdf", TestPdfs.withText("Java ve Spring Boot geliştiricisiyim."));

        mockMvc.perform(multipart("/analyze").file(cv).param("jobDescriptionText", JOB))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"match-score\">50<")))
                .andExpect(content().string(containsString("id=\"cv-file-info\"")))
                .andExpect(content().string(containsString("cv.pdf")))
                .andExpect(model().attribute("cvText", "Java ve Spring Boot geliştiricisiyim."));

        AnalysisRecord saved = repository.findAll().getFirst();
        assertThat(saved.getCvText()).isEqualTo("Java ve Spring Boot geliştiricisiyim.");
        assertThat(saved.getMatchedKeywordList()).containsExactly("java", "spring");
    }

    @Test
    void emptyFilePartFallsBackToPastedText() throws Exception {
        // Tarayıcılar dosya seçilmediğinde boş bir dosya parçası gönderir.
        MockMultipartFile noFile = new MockMultipartFile("cvFile", "", "application/octet-stream", new byte[0]);

        mockMvc.perform(multipart("/analyze").file(noFile)
                        .param("cvText", "Java ve Docker")
                        .param("jobDescriptionText", JOB))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"match-score\">50<")))
                .andExpect(content().string(not(containsString("id=\"cv-file-info\""))));

        assertThat(repository.findAll().getFirst().getCvText()).isEqualTo("Java ve Docker");
    }

    @Test
    void pdfWinsOverPastedText() throws Exception {
        MockMultipartFile cv = pdf("cv.pdf", TestPdfs.withText("Java Spring Docker Kubernetes"));

        mockMvc.perform(multipart("/analyze").file(cv)
                        .param("cvText", "Python")
                        .param("jobDescriptionText", JOB))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"match-score\">100<")));

        assertThat(repository.findAll().getFirst().getCvText()).isEqualTo("Java Spring Docker Kubernetes");
    }

    @Test
    void invalidPdfReturnsBadRequestKeepsInputsAndSavesNothing() throws Exception {
        MockMultipartFile notPdf = pdf("cv.pdf", "düz metin".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/analyze").file(notPdf)
                        .param("cvText", "Python")
                        .param("jobDescriptionText", JOB))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("id=\"error-message\"")))
                .andExpect(content().string(containsString("geçerli bir PDF değil")))
                .andExpect(model().attribute("cvText", "Python"))
                .andExpect(model().attribute("jobDescriptionText", JOB));

        assertThat(repository.count()).isZero();
    }

    @Test
    void pdfWithoutTextReturnsBadRequest() throws Exception {
        mockMvc.perform(multipart("/analyze").file(pdf("scan.pdf", TestPdfs.blank()))
                        .param("jobDescriptionText", JOB))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("okunabilir metin bulunamadı")));

        assertThat(repository.count()).isZero();
    }

    private static MockMultipartFile pdf(String name, byte[] bytes) {
        return new MockMultipartFile("cvFile", name, "application/pdf", bytes);
    }
}
