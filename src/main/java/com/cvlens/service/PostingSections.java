package com.cvlens.service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * İlanın zorunlu ve tercih edilen kısımları.
 *
 * <p>Ayrım yalnızca başlıklara bakar: "Tercih Sebebi", "Nice to have" gibi bir başlıktan sonrası tercih, "Aranan
 * Nitelikler", "Neler Sunuyoruz" gibi tanınan başka bir başlıktan sonrası yeniden zorunludur. Başlıksız metin zorunludur.
 * Başlık ya satırın tamamıdır ya da cümle başında ":" ile biter ("Tercihen: Kafka"). "Tercihen Java bilen" başlık değildir.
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
    private static final Pattern LIST_MARK = Pattern.compile("\\s*+[-*•–]\\s.*", Pattern.DOTALL);
    private static final Pattern DECORATION = Pattern.compile("^[\\s\\p{Z}#*_•–-]++|(?<![\\s\\p{Z}*_:?])[\\s\\p{Z}*_:?]++$");
    private static final Pattern TRAILING_NOTE = Pattern.compile("\\([^()]*+\\)$");

    private static final String NOUNS =
            "( (nitelik|özellik|beceri|yetkinlik|yetenek|teknoloji|konu|gereksinim|koşul|şart|olan|olacak|aranan|beklenen)[^ ]*)*";
    private static final String ENGLISH_NOUNS =
            "( (qualification|skill|requirement|experience|knowledge|competenc|technolog)[^ ]*)*";

    private static final Pattern PREFERRED_HEADING = heading(
            "tercihen" + NOUNS,
            "tercih (sebe|neden)[^ ]*" + NOUNS,
            "tercih (edilen|ettiğimiz)" + NOUNS,
            "artılar[^ ]*|artı (puan|değer)[^ ]*",
            "opsiyonel" + NOUNS,
            "olsa iyi olur",
            "(nice|good)[ -]to[ -]haves?" + ENGLISH_NOUNS,
            "(preferred|desirable|desired|optional)" + ENGLISH_NOUNS,
            "bonus (points|skills|qualifications)( (for|if)( you have)?)?");

    /** Tercih kısmını bitiren başlıklar. */
    private static final Pattern OTHER_HEADING = heading(
            "(zorunlu|gerekli|istenen|aranan|aranılan|beklenen|genel|teknik|temel|asgari)[^ ]*" + NOUNS,
            "(gereksinim|gereklilik|nitelik|yetkinlik|beceri|beklenti|sorumluluk|görevler|imkan)[^ ]*",
            "olmazsa olmaz[^ ]*" + NOUNS,
            "(iş|görev|pozisyon) (tanım|açıklama)[^ ]*",
            "((size|neler|ne) )*(sunuyoruz|sunduk[^ ]*)",
            "(sizi )?neler bekliyor",
            "yan hak[^ ]*|hakkımızda|biz kimiz|neden biz|lokasyon|başvuru",
            "(kullandığımız )?teknoloji[^ ]*",
            "çalışma (şekli|model|koşul|saat|yeri)[^ ]*",
            "((minimum|basic|key|core|job|technical) )?(required|requirement|qualification|responsibilit|skill|duties)[^ ]*"
                    + ENGLISH_NOUNS,
            "must[ -]haves?" + ENGLISH_NOUNS,
            "(what|who|why|how|about) [^ ]+( [^ ]+){0,4}",
            "((our|tech) )*stack|benefits|perks|the role|location");

    static PostingSections of(String posting) {
        StringBuilder required = new StringBuilder();
        StringBuilder preferred = new StringBuilder();
        boolean inPreferred = false;
        for (String line : LINE.split(posting)) {
            boolean lineIsPreferred = inPreferred;
            boolean listItem = LIST_MARK.matcher(line).matches();
            Matcher sentenceEnd = SENTENCE_END.matcher(line);
            int start = 0;
            while (start < line.length()) {
                int end = sentenceEnd.find() ? sentenceEnd.end() : line.length();
                String sentence = line.substring(start, end);
                int colon = sentence.indexOf(':');
                String heading = colon < 0 ? sentence : sentence.substring(0, colon);
                // ":" yoksa başlık satırın tamamı olmalı: "Bizimle çalış. Tercihen" başlık değildir.
                if (colon >= 0 || (start == 0 && end == line.length())) {
                    if (matches(PREFERRED_HEADING, heading)) {
                        lineIsPreferred = true;
                    } else if (matches(OTHER_HEADING, heading)) {
                        lineIsPreferred = false;
                    }
                }
                (lineIsPreferred ? preferred : required).append(sentence).append(PART_END);
                start = end;
            }
            // "- Tercih sebebi: Kafka" yalnızca kendi maddesini etiketler; "- Tercihen:" altındakileri de kapsar.
            if (!listItem || withoutDecoration(line).indexOf(':') < 0) {
                inPreferred = lineIsPreferred;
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
