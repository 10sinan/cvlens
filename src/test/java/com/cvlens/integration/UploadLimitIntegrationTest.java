package com.cvlens.integration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import com.cvlens.repository.AnalysisRepository;
import com.cvlens.service.ScoringService;

/**
 * Dosya boyutu sınırını gerçek bir Tomcat üzerinde doğrular (MockMvc multipart sınırlarını uygulamaz).
 */
@Tag("integration")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UploadLimitIntegrationTest {

    /** Sınırın (5 MB) 2 MB'tan fazla üstü: Tomcat'in bağlantıyı kesmeden hata sayfası döndüğünü de doğrular. */
    private static final int OVERSIZED_BYTES = 8 * 1024 * 1024;

    @LocalServerPort
    private int port;

    @Autowired
    private ScoringService scoringService;

    @Autowired
    private AnalysisRepository repository;

    @Test
    void oversizedUploadShowsFriendlyErrorWithHistory() {
        repository.deleteAll();
        scoringService.analyzeAndSave("Java", "Java Docker");

        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("cvFile", new ByteArrayResource(new byte[OVERSIZED_BYTES]) {
            @Override
            public String getFilename() {
                return "huge.pdf";
            }
        });
        form.add("jobDescriptionText", "Java");

        ResponseEntity<String> response = RestClient.create("http://localhost:" + port)
                .post().uri("/analyze")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(form)
                .retrieve()
                .onStatus(status -> true, (request, resp) -> { })
                .toEntity(String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE);
        assertThat(response.getBody())
                .contains("id=\"error-message\"")
                .contains("en fazla 5MB")
                .contains("id=\"history-table\"");
        assertThat(repository.count()).isEqualTo(1);
    }
}
