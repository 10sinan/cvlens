package com.cvlens.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.cvlens.e2e.pages.HomePage;
import com.cvlens.e2e.support.AbstractE2ETest;
import com.cvlens.support.TestPdfs;

/**
 * Tarayıcıdan gerçek dosya seçerek PDF CV yükleme senaryoları.
 */
class PdfUploadE2ETest extends AbstractE2ETest {

    @TempDir
    Path tempDir;

    private HomePage home;

    @BeforeEach
    void openHomePage() {
        home = HomePage.open(driver, baseUrl());
    }

    @Test
    void uploadedPdfIsAnalyzedAndItsTextShown() throws IOException {
        Path cv = Files.write(tempDir.resolve("cv.pdf"), TestPdfs.withText("Java ve Spring Boot geliştiricisiyim."));

        home.analyzeWithPdf(cv, "Java, Spring, Docker, Kubernetes");

        assertThat(home.matchScore()).isEqualTo("50");
        assertThat(home.missingKeywords()).containsExactly("docker", "kubernetes");
        assertThat(home.cvFileInfo()).contains("cv.pdf");
        assertThat(home.cvText()).isEqualTo("Java ve Spring Boot geliştiricisiyim.");
        assertThat(home.historyScores()).containsExactly("50%");
    }

    @Test
    void invalidPdfShowsError() throws IOException {
        Path fake = Files.writeString(tempDir.resolve("cv.pdf"), "aslında düz metin");

        home.analyzeWithPdf(fake, "Java");

        assertThat(home.errorMessage()).contains("geçerli bir PDF değil");
        assertThat(home.hasResult()).isFalse();
    }

    @Test
    void oversizedPdfShowsSizeErrorAndKeepsInputs() throws IOException {
        Path huge = Files.write(tempDir.resolve("huge.pdf"), new byte[5 * 1024 * 1024 + 1]);

        home.tryOversizedPdf(huge, "Java", "Java, Docker");

        assertThat(home.errorMessage()).contains("en fazla 5MB");
        assertThat(home.cvText()).isEqualTo("Java");
        assertThat(home.jobText()).isEqualTo("Java, Docker");
        assertThat(home.hasResult()).isFalse();
    }

    @Test
    void pdfAtSizeLimitIsSentToServer() throws IOException {
        Path atLimit = Files.write(tempDir.resolve("limit.pdf"), new byte[5 * 1024 * 1024]);

        home.analyzeWithPdf(atLimit, "Java");

        // Boyutu uygun ama içeriği PDF değil: bu mesaj yalnızca sunucudan gelebilir.
        assertThat(home.errorMessage()).contains("geçerli bir PDF değil");
    }
}
