package com.cvlens.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.CookieManager;
import java.net.http.HttpClient;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import com.cvlens.model.RoleName;
import com.cvlens.repository.AnalysisRepository;
import com.cvlens.repository.UserRepository;
import com.cvlens.service.ScoringService;
import com.cvlens.service.UserService;

/**
 * Dosya boyutu sınırını gerçek bir Tomcat üzerinde doğrular (MockMvc multipart sınırlarını uygulamaz).
 */
@Tag("integration")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UploadLimitIntegrationTest {

    /** Sınırın (5 MB) 2 MB'tan fazla üstü: Tomcat'in bağlantıyı kesmeden hata sayfası döndüğünü de doğrular. */
    private static final int OVERSIZED_BYTES = 8 * 1024 * 1024;

    private static final String EMAIL = "ayse@example.com";
    private static final String PASSWORD = "gizli-sifre-1";

    @LocalServerPort
    private int port;

    @Autowired
    private ScoringService scoringService;

    @Autowired
    private AnalysisRepository repository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Test
    void oversizedUploadShowsFriendlyErrorWithHistory() {
        repository.deleteAll();
        userRepository.deleteAll();
        userService.register("Ayşe", EMAIL, PASSWORD, RoleName.ADAY);
        RestClient client = loggedInClient();
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(EMAIL, null));
        try {
            scoringService.analyzeAndSave("Java", "Java Docker");
        } finally {
            SecurityContextHolder.clearContext();
        }

        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("cvFile", new ByteArrayResource(new byte[OVERSIZED_BYTES]) {
            @Override
            public String getFilename() {
                return "huge.pdf";
            }
        });
        form.add("jobDescriptionText", "Java");

        ResponseEntity<String> response = client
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

    /** Oturum çerezini taşıyan, formla giriş yapmış istemci. */
    private RestClient loggedInClient() {
        HttpClient http = HttpClient.newBuilder().cookieHandler(new CookieManager())
                .followRedirects(HttpClient.Redirect.NORMAL).build();
        RestClient client = RestClient.builder().baseUrl("http://localhost:" + port)
                // Tamponlama, tarayıcılar gibi Content-Length gönderir (yoksa istek parçalı gider).
                .requestFactory(new BufferingClientHttpRequestFactory(new JdkClientHttpRequestFactory(http))).build();
        MultiValueMap<String, String> login = new LinkedMultiValueMap<>();
        login.add("username", EMAIL);
        login.add("password", PASSWORD);
        login.add("_csrf", csrfToken(client, "/login"));
        client.post().uri("/login").contentType(MediaType.APPLICATION_FORM_URLENCODED).body(login)
                .retrieve().toBodilessEntity();
        return client;
    }

    private static String csrfToken(RestClient client, String page) {
        Matcher token = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"")
                .matcher(client.get().uri(page).retrieve().body(String.class));
        assertThat(token.find()).isTrue();
        return token.group(1);
    }
}
