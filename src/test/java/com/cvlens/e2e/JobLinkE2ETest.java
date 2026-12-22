package com.cvlens.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import com.cvlens.e2e.pages.HomePage;
import com.cvlens.e2e.support.AbstractE2ETest;
import com.cvlens.support.FakeJobSite;

/**
 * Tarayıcıdan ilan linki girme senaryoları; ilan sitesi yerel bir sahte sunucudur.
 */
@TestPropertySource(properties = "cvlens.job-fetch.allow-loopback=true")
class JobLinkE2ETest extends AbstractE2ETest {

    private static final String CV = "Java ve Spring Boot geliştiricisiyim.";
    private static final String JOB = "Java, Spring, Docker, Kubernetes";

    private FakeJobSite site;
    private HomePage home;

    @BeforeEach
    void openHomePage() {
        site = new FakeJobSite();
        home = HomePage.open(driver, baseUrl());
    }

    @AfterEach
    void stopSite() {
        site.close();
    }

    @Test
    void linkedJobIsAnalyzedAndItsTextShown() {
        String url = site.page("/ilan", "<nav>Menü</nav><p>" + JOB + "</p>");

        home.analyzeWithJobLink(CV, url);

        assertThat(home.matchScore()).isEqualTo("50");
        assertThat(home.missingKeywords()).containsExactly("docker", "kubernetes");
        assertThat(home.jobText()).isEqualTo(JOB);
        assertThat(home.jobUrlInfo()).contains(url);
        assertThat(home.jobUrl()).isEmpty();
    }

    @Test
    void userCanPasteTextAfterLinkFails() {
        String url = site.respond("/ilan", 403, "text/html", new byte[0]);

        home.analyzeWithJobLink(CV, url);

        assertThat(home.errorMessage()).contains("izin vermiyor").contains("yapıştırmayı deneyin");
        assertThat(home.hasResult()).isFalse();
        assertThat(home.cvText()).isEqualTo(CV);

        home.retryWithJobText(JOB);

        assertThat(home.matchScore()).isEqualTo("50");
    }
}
