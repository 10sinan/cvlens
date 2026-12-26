package com.cvlens.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PostingSectionsTest {

    @Test
    void postingWithoutHeadingsIsRequired() {
        assertSections("Java ve Docker bilen arkadaşlar arıyoruz.\n- Kafka", "Java Docker Kafka", "");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Tercihen", "Tercihen:", "TERCİHEN", "Tercih Sebebi", "TERCİH SEBEBİ", "TERCIH SEBEBI:", "Tercih Sebepleri",
            "Tercih sebebi olacak nitelikler:", "Tercih Edilen Nitelikler", "Tercih edilen yetkinlikler:", "Tercih Nedeni",
            "Artı Puan", "Artılar:", "Olsa iyi olur:", "Nice to have", "NICE TO HAVE:", "Nice-to-haves", "Good to have",
            "Preferred", "Preferred Qualifications", "Preferred skills:", "Bonus points:", "Desirable skills", "Optional:",
            "## Tercihen", "**Tercihen:**", "**Tercihen**:", "- Tercihen:", "Preferred Skills (Nice to Have)", "Tercih sebebi (zorunlu değil):", "• Tercih Sebebi", "  Tercihen  :  "
    })
    void preferredHeadingStartsPreferredSection(String heading) {
        assertSections("Java\n" + heading + "\n- Kafka\n\nRedis", "Java", "Kafka Redis");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Zorunlu", "Zorunlu:", "Zorunlu Nitelikler", "Aranan Nitelikler", "ARANAN NİTELİKLER:", "Genel Nitelikler", "Nitelikler",
            "Gereksinimler", "Gerekli beceriler:", "Beklentilerimiz", "Olmazsa olmazlar", "Teknik Yetkinlikler",
            "Sorumluluklar", "İş Tanımı", "Görev Tanımı", "Neler Sunuyoruz", "Neler sunuyoruz?", "Sunduklarımız", "Size sunduklarımız:",
            "Yan Haklar", "Hakkımızda", "Biz Kimiz?", "Teknolojiler:", "Çalışma Şekli",
            "Required", "Requirements", "Required skills:", "Must have", "Must-haves:", "Qualifications", "Minimum Qualifications",
            "Responsibilities", "What you'll need", "What you’ll do", "What we offer", "About us", "Who we are", "Benefits",
            "Our tech stack:", "## Gereksinimler", "**Zorunlu:**", "- Zorunlu:"
    })
    void otherHeadingEndsPreferredSection(String heading) {
        assertSections("Tercihen\nKafka\n" + heading + "\nJava", "Java", "Kafka");
    }

    @Test
    void labelsWorkInsideOneLine() {
        assertSections("Zorunlu: Java, Docker. Tercihen: Kafka, Redis; Zorunlu: SQL", "Java Docker SQL", "Kafka Redis");
    }

    @Test
    void labelledListItemChangesOnlyItsOwnLine() {
        assertSections("- Java\n- Tercih sebebi: Kafka. Redis\n- Docker", "Java Docker", "Kafka Redis");
        assertSections("Tercihen\n- Kafka\n- Zorunlu: Java\n- Redis", "Java", "Kafka Redis");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Tercihen Bilgisayar Mühendisliği mezunu", "- Tercihen 3 yıl deneyimli", "Uzaktan çalışma tercih edilir",
            "En çok tercih edilen e-ticaret şirketiyiz", "Yıllık bonus", "Bonus", "We are the preferred partner of banks",
            "Work with your preferred tools", "Tercihen saat 10:30"
    })
    void sentenceMentioningPreferenceIsNotAHeading(String line) {
        assertSections(line + "\nJava", "Java", "");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "- Teknik konulara ilgi", "Bulut: ", "- Required reading of RFCs", "Kubernetes yönetimi",
            "Bu konuda zorunlu eğitim almış olmak ve sertifika sahibi olmak"
    })
    void ordinaryLineDoesNotEndPreferredSection(String line) {
        assertSections("Tercihen\n" + line + "\nKafka", "", "Kafka");
    }

    @Test
    void textOfDifferentPartsIsNotJoined() {
        PostingSections sections = PostingSections.of("Zorunlu: Spring\nTercihen: Kafka\nZorunlu: Boot");

        assertThat(new SkillCatalog().requiredBy(sections.required())).containsExactly("spring");
    }

    @Test
    void textIsKeptAsWritten() {
        PostingSections sections = PostingSections.of("İYİ Go, Node.js\r\nTercihen: REST API'ler (ASP.NET)");

        assertThat(sections.required()).contains("İYİ Go, Node.js");
        assertThat(sections.preferred()).contains("REST API'ler (ASP.NET)");
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", " ", ":", ".", "\n", "- ", "*", "tercihen ", "tercih ", "tercihen: a. ", "what "})
    void hugeTextIsReadQuickly(String unit) {
        String text = unit.repeat(400_000 / unit.length());
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> PostingSections.of(text));
    }

    /** Karşılaştırma yalnızca beceri adlarına bakar; ayraçlar ve sıradan kelimeler önemsizdir. */
    private static void assertSections(String posting, String required, String preferred) {
        PostingSections sections = PostingSections.of(posting);

        assertThat(skills(sections.required())).as("zorunlu: " + sections).isEqualTo(required);
        assertThat(skills(sections.preferred())).as("tercih: " + sections).isEqualTo(preferred);
    }

    private static String skills(String text) {
        return Pattern.compile("\\b(Java|Docker|Kafka|Redis|SQL)\\b").matcher(text).results()
                .map(MatchResult::group).collect(Collectors.joining(" "));
    }
}
