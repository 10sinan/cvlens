package com.cvlens.service;

import java.util.regex.Pattern;

/**
 * Metindeki e-posta, telefon ve kimlik numaralarını, http/www ile başlayan linkleri ve bilinen profil
 * linklerini (LinkedIn, GitHub vb.) gizler. Puanlamaya katkıları yoktur; dış servise gönderilmemeleri
 * için kullanılır.
 *
 * <p>İsim, adres ve "ayse.dev" gibi yalın alan adlarını tanımaz; ikincisi "Node.js" gibi teknoloji
 * adlarından güvenle ayırt edilemez.
 */
final class ContactInfoMasker {

    /** Uzunluk sınırları çok uzun metinlerde yavaşlamayı, "++" ise çok parçalı adreslerde yığın taşmasını önler. */
    private static final Pattern EMAIL =
            Pattern.compile("[\\p{L}\\p{N}._%+-]{1,64}@[\\p{L}\\p{N}-]{1,63}(?:\\.[\\p{L}\\p{N}-]{1,63})++");
    private static final Pattern LINK = Pattern.compile(
            "(?:https?://|www\\.|(?:[a-z]{2,3}\\.)?(?:linkedin|github|gitlab|medium|instagram)\\.com/"
                    + "|bitbucket\\.org/|[a-z0-9-]{1,39}\\.github\\.io)\\S*", Pattern.CASE_INSENSITIVE);
    /** "+" ile başlayan uluslararası numara; "C++17 2019 - 2023" ve "+10.000.000" numara değildir. */
    private static final Pattern INTERNATIONAL_PHONE = Pattern.compile(
            "(?<![\\p{L}\\p{N}+])\\+(?!\\d{1,3}(?:\\.\\d{3})+(?![\\d.]))\\d(?:[\\h()./\\p{Pd}]{0,3}\\d){7,14}(?!\\d)");
    /**
     * İlk seçenek 0 veya 90 ile başlayan numaralardır; ayırıcılar ve gruplama serbesttir. Başında önek olmayan
     * numaralar (532 123 45 67) tarihlerle karışmasın diye yalnızca alışılmış gruplamayla tanınır.
     */
    private static final Pattern TURKISH_PHONE = Pattern.compile(
            "(?<!\\d)\\(?(?:90\\h?\\(?0?|0)\\h?\\(?[2-58]\\d{2}\\)?(?:[\\h./\\p{Pd}]{0,3}\\d){7}(?!\\d)"
                    + "|(?<!\\d)\\(?[2-5]\\d{2}\\)?[\\h.-]{0,3}\\d{3}[\\h.-]?\\d{2}[\\h.-]?\\d{2}(?!\\d)");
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
