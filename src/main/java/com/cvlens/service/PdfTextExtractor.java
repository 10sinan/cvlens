package com.cvlens.service;

import java.io.IOException;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

/**
 * Yüklenen PDF CV'nin metnini Apache PDFBox ile çıkarır.
 *
 * <p>Okunamayan her durum, kullanıcıya gösterilecek Türkçe bir mesajla
 * {@link IllegalArgumentException} olarak bildirilir.
 */
@Service
public class PdfTextExtractor {

    /**
     * @throws IllegalArgumentException dosya boşsa, PDF değilse/bozuksa, şifreliyse veya içinde metin yoksa
     */
    public String extractText(byte[] pdfBytes) {
        if (pdfBytes == null || pdfBytes.length == 0) {
            throw new IllegalArgumentException("Yüklenen PDF dosyası boş.");
        }
        String text;
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            text = new PDFTextStripper().getText(document);
        } catch (InvalidPasswordException e) {
            throw new IllegalArgumentException("PDF şifreli olduğu için okunamadı. Şifresiz bir PDF yükleyin "
                    + "veya CV metnini yapıştırın.", e);
        } catch (IOException e) {
            throw new IllegalArgumentException("Yüklenen dosya geçerli bir PDF değil veya bozuk.", e);
        }
        if (text.isBlank()) {
            throw new IllegalArgumentException("PDF'te okunabilir metin bulunamadı (taranmış/resim bir CV olabilir). "
                    + "CV metnini yapıştırmayı deneyin.");
        }
        return text.strip();
    }
}
