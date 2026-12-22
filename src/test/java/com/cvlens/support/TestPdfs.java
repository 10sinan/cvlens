package com.cvlens.support;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

/**
 * Testler için bellekte PDF üretir; depoya ikili (binary) PDF dosyası koymak gerekmez.
 */
public final class TestPdfs {

    /** PDFBox jar'ında gelen, Türkçe karakterleri (ş, ğ, ı, İ) içeren yazı tipi. */
    private static final String UNICODE_FONT = "/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf";

    private TestPdfs() {
    }

    /** Her satırı ayrı bir satır olarak yazan tek sayfalık PDF (Türkçe karakter destekli). */
    public static byte[] withText(String... lines) {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (InputStream fontStream = TestPdfs.class.getResourceAsStream(UNICODE_FONT)) {
                PDFont font = PDType0Font.load(document, fontStream);
                writeLines(document, page, font, lines);
            }
            return toBytes(document);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Standart Helvetica yazı tipiyle (sadece ASCII) yazılmış PDF. */
    public static byte[] withAsciiText(String... lines) {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            writeLines(document, page, new PDType1Font(Standard14Fonts.FontName.HELVETICA), lines);
            return toBytes(document);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Hiç metin içermeyen PDF (ör. taranmış, sadece resimden oluşan bir CV gibi). */
    public static byte[] blank() {
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage());
            return toBytes(document);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Açmak için kullanıcı şifresi isteyen PDF. */
    public static byte[] passwordProtected(String text, String userPassword) {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            writeLines(document, page, new PDType1Font(Standard14Fonts.FontName.HELVETICA), text);
            StandardProtectionPolicy policy = new StandardProtectionPolicy("owner-secret", userPassword, new AccessPermission());
            policy.setEncryptionKeyLength(128);
            document.protect(policy);
            return toBytes(document);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void writeLines(PDDocument document, PDPage page, PDFont font, String... lines) throws IOException {
        try (PDPageContentStream content = new PDPageContentStream(document, page)) {
            content.beginText();
            content.setFont(font, 12);
            content.setLeading(16);
            content.newLineAtOffset(50, 700);
            for (String line : lines) {
                content.showText(line);
                content.newLine();
            }
            content.endText();
        }
    }

    private static byte[] toBytes(PDDocument document) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        document.save(out);
        return out.toByteArray();
    }
}
