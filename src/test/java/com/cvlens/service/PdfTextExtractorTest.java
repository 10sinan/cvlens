package com.cvlens.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.cvlens.support.TestPdfs;

class PdfTextExtractorTest {

    private final PdfTextExtractor extractor = new PdfTextExtractor();

    @Test
    void extractsTextFromPdf() {
        byte[] pdf = TestPdfs.withAsciiText("Java Developer", "Spring Boot, Docker");

        String text = extractor.extractText(pdf);

        assertThat(text).contains("Java Developer").contains("Spring Boot, Docker");
    }

    @Test
    void extractsTurkishCharacters() {
        byte[] pdf = TestPdfs.withText("Yazılım Geliştirici — İstanbul", "Kubernetes ve Docker deneyimi, şirket içi eğitim");

        String text = extractor.extractText(pdf);

        assertThat(text).contains("Yazılım Geliştirici").contains("İstanbul").contains("şirket içi eğitim");
    }

    @Test
    void extractedTextHasNoSurroundingWhitespace() {
        String text = extractor.extractText(TestPdfs.withAsciiText("Java"));

        assertThat(text).isEqualTo("Java");
    }

    @Test
    void rejectsNullOrEmptyContent() {
        assertThatThrownBy(() -> extractor.extractText(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("boş");
        assertThatThrownBy(() -> extractor.extractText(new byte[0]))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("boş");
    }

    @Test
    void rejectsNonPdfContent() {
        byte[] notPdf = "Bu bir PDF değil, düz metin.".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> extractor.extractText(notPdf))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("geçerli bir PDF değil");
    }

    @Test
    void rejectsPdfWithoutText() {
        assertThatThrownBy(() -> extractor.extractText(TestPdfs.blank()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("okunabilir metin bulunamadı");
    }

    @Test
    void rejectsPasswordProtectedPdf() {
        byte[] pdf = TestPdfs.passwordProtected("Java", "gizli");

        assertThatThrownBy(() -> extractor.extractText(pdf))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("şifreli");
    }
}
