package com.cvlens.service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * İlanın zorunlu ve tercih edilen kısımları.
 *
 * <p>Ayrım yalnızca başlıklara bakar: "Tercih Sebebi", "Nice to have" gibi bir başlıktan sonrası tercih, "Aranan
 * Nitelikler", "Neler Sunuyoruz" gibi tanınan başka bir başlıktan sonrası yeniden zorunludur. Başlıksız metin zorunludur.
 * Tek başına duran başlık altındaki satırları, "Tercihen: Kafka" gibi içeriği yanında olan etiket yalnızca kendi satırını
 * kapsar. "Tercihen Java bilen" başlık değildir.
 *
 * @param required  zorunlu kısım; başlıklar ve ilanın genel metni dahil
 * @param preferred tercih kısmı
 */
record PostingSections(String required, String preferred) {

    private static final int MAX_HEADING_LENGTH = 60;
    /** Ayrı kısımlardan gelen kelimeler tek beceri adı gibi birleşmesin. */
    private static final String PART_END = " ,\n";

    private static final Pattern LINE = Pattern.compile("\\R");
    /** Cümle sonu; "Node.js" ve ".NET" içindeki nokta değildir. */
    private static final Pattern SENTENCE_END = Pattern.compile("[.;!?](?=\\s)");
    /** "2. Tercih Sebebi" satırındaki numara; noktası cümle sonu sanılmasın. */
    private static final Pattern LIST_NUMBER = Pattern.compile("^[\\s\\p{Z}]*+\\d{1,2}[.)](?=[\\s\\p{Z}])");
    /** Başlığın çevresindeki madde işareti, emoji, "**" ve ":" gibi işaretler. */
    private static final Pattern DECORATION =
            Pattern.compile("^[^\\p{L}\\p{N}]++|(?<![^\\p{L}\\p{N})])[^\\p{L}\\p{N})]++$");
    private static final Pattern TRAILING_NOTE = Pattern.compile("\\([^()]*+\\)$");

    private static final String NOUNS =
            "( (nitelik|özellik|beceri|yetkinlik|yetenek|teknoloji|konu|gereksinim|koşul|şart|olan|olacak|aranan|beklenen)[^ ]*)*";
    private static final String ENGLISH_NOUNS =
            "( (qualification|skill|requirement|experience|knowledge|competenc|technolog)[^ ]*)*";

    /** "İş Tanımı ve Sorumluluklar" */
    private static final String AND_MORE = "( (ve|and|&) [^ ]+)?";

    private static final Pattern PREFERRED_HEADING = heading(
            "tercihen" + NOUNS,
            "tercih (sebe|neden)[^ ]*" + NOUNS,
            "tercih (edilen|ettiğimiz)" + NOUNS,
            "tercihler|pluses|artılar[^ ]*|artı (puan|değer|sayıl)[^ ]*",
            "opsiyonel" + NOUNS,
            "olsa iyi olur",
            "(nice|good)[ -]to[ -]haves?" + ENGLISH_NOUNS,
            "(preferred|desirable|desired|optional)" + ENGLISH_NOUNS,
            "(bonus|extra) (points|skills|qualifications)( (for|if)( you [^ ]+)?)?");

    /** Tercih kısmını bitiren başlıklar. */
    private static final Pattern OTHER_HEADING = heading(
            "(zorunlu|gerekli|istenen|aranan|aranılan|aradığımız|beklenen|genel|teknik|kişisel|temel|asgari)[^ ]*" + NOUNS,
            "(gereksinim|gereklilik|nitelik|yetkinlik|beceri|beklenti|sorumluluk|görevler|imkan)[^ ]*",
            "aradığımız (kişi|aday|profil)[^ ]*",
            "olmazsa olmaz[^ ]*" + NOUNS,
            "(iş|görev|pozisyon) (tanım|açıklama)[^ ]*" + AND_MORE,
            "(eğitim|education)" + AND_MORE,
            "((size|neler|ne) )*(sunuyoruz|sunduk[^ ]*)",
            "(sizi )?neler bekliyor",
            "yan hak[^ ]*|hakkımızda|biz kimiz|neden biz|lokasyon|başvuru",
            "(kullandığımız )?teknoloji[^ ]*",
            "çalışma (şekli|model|koşul|saat|yeri)[^ ]*",
            "((minimum|basic|key|core|job|technical) )?(required|requirement|qualification|responsibilit|skill|duties)[^ ]*"
                    + ENGLISH_NOUNS + AND_MORE,
            "must[ -]haves?" + ENGLISH_NOUNS,
            "(what|who|why|how|about) (we|you|us|our|the|this|join|work)[^ ]*( [^ ]+){0,4}",
            "((the|your|our) )?(ideal candidate|profile)",
            "((our|tech) )*stack|benefits|perks|the role|location");

    static PostingSections of(String posting) {
        StringBuilder required = new StringBuilder();
        StringBuilder preferred = new StringBuilder();
        boolean sectionIsPreferred = false;
        boolean partIsPreferred = false;
        for (String numberedLine : LINE.split(posting)) {
            String line = LIST_NUMBER.matcher(numberedLine).replaceFirst("").strip();
            Matcher sentenceEnd = SENTENCE_END.matcher(line);
            int start = 0;
            while (start < line.length()) {
                int end = sentenceEnd.find() ? sentenceEnd.end() : line.length();
                String sentence = line.substring(start, end);
                int colon = sentence.indexOf(':');
                String heading = colon < 0 ? sentence : sentence.substring(0, colon);
                boolean startsPreferred = matches(PREFERRED_HEADING, heading);
                // ":" yoksa başlık satırın tamamı olmalı: "Bizimle çalış. Tercihen" başlık değildir.
                boolean canBeHeading = colon >= 0 || (start == 0 && end == line.length());
                if (canBeHeading && (startsPreferred || matches(OTHER_HEADING, heading))) {
                    partIsPreferred = startsPreferred;
                    if (end == line.length() && withoutDecoration(sentence.substring(heading.length())).isEmpty()) {
                        sectionIsPreferred = startsPreferred;
                    }
                }
                (partIsPreferred ? preferred : required).append(sentence).append(PART_END);
                start = end;
            }
            if (!line.endsWith(",")) {
                partIsPreferred = sectionIsPreferred;
            }
        }
        return new PostingSections(required.toString(), preferred.toString());
    }

    private static boolean matches(Pattern headings, String text) {
        if (text.length() > MAX_HEADING_LENGTH) {
            return false;
        }
        String name = withoutDecoration(TRAILING_NOTE.matcher(withoutDecoration(text)).replaceFirst(""));
        return headings.matcher(SkillCatalog.toLowerCase(name)).matches();
    }

    private static String withoutDecoration(String text) {
        return DECORATION.matcher(text).replaceAll("");
    }

    /** Kalıplar karşılaştırılacak metinle aynı biçime çevrilir (küçük harf, "ı" = "i"). */
    private static Pattern heading(String... alternatives) {
        return Pattern.compile(SkillCatalog.toLowerCase(String.join("|", alternatives)));
    }
}
