package com.cvlens.service;

import java.util.regex.Pattern;

/**
 * Metindeki e-posta, telefon, link ve kimlik numaralarını gizler.
 * Puanlamaya katkıları yoktur; dış servise gönderilmemeleri için kullanılır. İsim ve adresleri tanımaz.
 */
final class ContactInfoMasker {

    /** Uzunluk sınırları, '@' içermeyen çok uzun metinlerde aramanın yavaşlamasını önler. */
    private static final Pattern EMAIL =
            Pattern.compile("[\\p{L}\\p{N}._%+-]{1,64}@[\\p{L}\\p{N}-]{1,63}(?:\\.[\\p{L}\\p{N}-]{1,63})+");
    private static final Pattern LINK = Pattern.compile(
            "(?:https?://|www\\.|(?:[a-z]{2,3}\\.)?(?:linkedin|github)\\.com/)\\S+", Pattern.CASE_INSENSITIVE);
    /** "+" ile başlayan uluslararası numara. */
    private static final Pattern INTERNATIONAL_PHONE = Pattern.compile("\\+\\d(?:[\\h().-]{0,3}\\d){7,14}(?!\\d)");
    /** 0532 123 45 67, 0(532) 123 45 67, (0532) 1234567, 532-123-45-67 ... Tarih aralıklarıyla eşleşmez. */
    private static final Pattern TURKISH_PHONE = Pattern.compile(
            "(?<!\\d)(?:\\(?0\\h?)?\\(?[2-5]\\d{2}\\)?[\\h.-]{0,3}\\d{3}[\\h.-]?\\d{2}[\\h.-]?\\d{2}(?!\\d)");
    private static final Pattern NATIONAL_ID = Pattern.compile("(?<!\\d)[1-9]\\d{10}(?!\\d)");

    private ContactInfoMasker() {
    }

    static String mask(String text) {
        String masked = LINK.matcher(text).replaceAll("[link]");
        masked = EMAIL.matcher(masked).replaceAll("[e-posta]");
        masked = INTERNATIONAL_PHONE.matcher(masked).replaceAll("[telefon]");
        masked = TURKISH_PHONE.matcher(masked).replaceAll("[telefon]");
        return NATIONAL_ID.matcher(masked).replaceAll("[kimlik no]");
    }
}
