package com.cvlens.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cvlens.model.AnalysisRecord;
import com.cvlens.repository.AnalysisRepository;

/**
 * CV ile iş ilanını ilandaki bilişim becerilerine göre puanlar.
 *
 * <p>Algoritma: ilandaki benzersiz beceriler ({@link SkillCatalog}) zorunlu ve tercih edilen olarak ikiye ayrılır
 * ({@link PostingSections}). Uyum yüzdesi, zorunluların CV'de bulunma oranının %{@value #REQUIRED_WEIGHT}'i ile
 * tercihlerin oranının %{@value #PREFERRED_WEIGHT}'sidir. İlanda yalnız biri varsa o %100 sayılır. İki kısımda da geçen
 * beceri zorunludur. "Arıyoruz", "dinamik" gibi sıradan kelimeler sayılmaz.
 *
 * <p>İlanda {@value #MIN_SKILLS} beceriden azı tanınırsa bu oran anlamsız olur; bunun yerine iki metnin
 * stop-word'ler dışındaki tüm kelimeleri karşılaştırılır ve sonuç {@code generalWords} ile işaretlenir.
 */
@Service
public class ScoringService {

    /** Harf, rakam, '+' ve '#' dışındaki her karakter ayırıcıdır ("c++", "c#" korunur). */
    private static final Pattern NON_WORD = Pattern.compile("[^\\p{L}\\p{N}+#]+");
    private static final Pattern LEADING_SYMBOLS = Pattern.compile("^[+#]+");
    private static final Pattern HAS_LETTER_OR_DIGIT = Pattern.compile(".*[\\p{L}\\p{N}].*");
    private static final int MIN_KEYWORD_LENGTH = 2;
    private static final int MIN_SKILLS = 3;
    private static final int REQUIRED_WEIGHT = 80;
    private static final int PREFERRED_WEIGHT = 20;

    static final Set<String> STOP_WORDS = Set.of(
            // Türkçe
            "ve", "veya", "ile", "bir", "bu", "şu", "o", "da", "de", "ki", "mi", "mı", "mu", "mü",
            "için", "gibi", "kadar", "olarak", "olan", "olmak", "en", "çok", "daha", "her", "ya",
            "ama", "fakat", "ancak", "hem", "ise", "ne", "biz", "siz", "sen", "ben", "onlar",
            "bizim", "sizin", "tüm", "bütün", "az", "sahip", "iyi", "yıl", "yılı", "aranan",
            "nitelikler", "tercihen", "tercih", "edilir", "olması", "konusunda", "deneyimli",
            // İngilizce
            "the", "a", "an", "and", "or", "of", "to", "in", "on", "for", "with", "at", "by",
            "from", "as", "is", "are", "was", "were", "be", "been", "being", "this", "that",
            "these", "those", "it", "its", "we", "you", "our", "your", "they", "their", "i",
            "will", "would", "should", "can", "could", "must", "have", "has", "had", "do", "does",
            "not", "but", "if", "than", "then", "so", "such", "into", "about", "who", "which",
            "what", "all", "any", "some", "more", "most", "other", "experience", "years", "year",
            "strong", "good", "plus", "etc");

    private final AnalysisRepository analysisRepository;
    private final SkillCatalog skillCatalog;

    public ScoringService(AnalysisRepository analysisRepository, SkillCatalog skillCatalog) {
        this.analysisRepository = analysisRepository;
        this.skillCatalog = skillCatalog;
    }

    /**
     * Metinleri puanlar ve sonucu veritabanına kaydeder.
     *
     * @throws IllegalArgumentException metinlerden biri null/boşsa veya anlamlı kelime içermiyorsa
     */
    @Transactional
    public AnalysisRecord analyzeAndSave(String cvText, String jobDescriptionText) {
        return save(cvText, jobDescriptionText, score(cvText, jobDescriptionText), null);
    }

    /** Hesaplanmış puanı, varsa yapay zekâ değerlendirmesiyle (yoksa null) birlikte kaydeder. */
    @Transactional
    public AnalysisRecord save(String cvText, String jobDescriptionText, ScoreResult result, AiReview aiReview) {
        AnalysisRecord record = new AnalysisRecord(cvText.strip(), jobDescriptionText.strip(),
                result.matchScore(), result.matchedKeywords(), result.missingKeywords());
        if (aiReview != null && aiReview.score() != null) {
            record.addAiReview(aiReview.score(), aiReview.suggestions());
        }
        return analysisRepository.save(record);
    }

    /** Kullanıcının kendi analizleri, en yenisi önce. */
    @Transactional(readOnly = true)
    public List<AnalysisRecord> findHistory(String username) {
        return analysisRepository.findAllByCreatedByOrderByCreatedAtDescIdDesc(username);
    }

    /**
     * Veritabanına dokunmadan puan hesaplar.
     *
     * @throws IllegalArgumentException metinlerden biri null/boşsa veya anlamlı kelime içermiyorsa
     */
    public ScoreResult score(String cvText, String jobDescriptionText) {
        requireText(cvText, "CV metni");
        requireText(jobDescriptionText, "İş ilanı metni");

        Set<String> cvKeywords = extractKeywords(cvText);
        if (cvKeywords.isEmpty()) {
            throw new IllegalArgumentException("CV metninde anlamlı bir kelime bulunamadı.");
        }

        PostingSections sections = PostingSections.of(jobDescriptionText);
        Set<String> requiredSkills = skillCatalog.requiredBy(sections.required());
        Set<String> preferredSkills = skillCatalog.requiredBy(sections.preferred());
        preferredSkills.removeAll(requiredSkills);
        if (requiredSkills.size() + preferredSkills.size() >= MIN_SKILLS) {
            return compare(requiredSkills, preferredSkills, skillCatalog.foundIn(cvText), false);
        }
        Set<String> jobKeywords = extractKeywords(jobDescriptionText);
        if (jobKeywords.isEmpty()) {
            throw new IllegalArgumentException("İş ilanında anlamlı bir anahtar kelime bulunamadı.");
        }
        return compare(jobKeywords, Set.of(), cvKeywords, true);
    }

    /** {@code required} ve {@code preferred} ortak eleman içermez ve en az biri doludur. */
    private static ScoreResult compare(Set<String> required, Set<String> preferred, Set<String> cvKeywords,
                                       boolean generalWords) {
        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String keyword : required) {
            (cvKeywords.contains(keyword) ? matched : missing).add(keyword);
        }
        int matchedRequired = matched.size();
        for (String keyword : preferred) {
            (cvKeywords.contains(keyword) ? matched : missing).add(keyword);
        }

        int score = percentage(matchedRequired, required.size(), matched.size() - matchedRequired, preferred.size());
        return new ScoreResult(score, List.copyOf(matched), List.copyOf(missing), generalWords);
    }

    private static int percentage(int matchedRequired, int required, int matchedPreferred, int preferred) {
        if (preferred == 0) {
            return (int) Math.round(matchedRequired * 100.0 / required);
        }
        if (required == 0) {
            return (int) Math.round(matchedPreferred * 100.0 / preferred);
        }
        // Tek bölme: ayrı ayrı bölünen oranların kayan nokta hatası yarım puanları aşağı yuvarlatabilir.
        long points = (long) REQUIRED_WEIGHT * matchedRequired * preferred + (long) PREFERRED_WEIGHT * matchedPreferred * required;
        return (int) Math.round((double) points / ((long) required * preferred));
    }

    /**
     * Metni normalize eder ve benzersiz anahtar kelimeleri metindeki geçiş sırasıyla döner:
     * küçük harf, noktalama temizliği, stop-word ve tek karakterli kelime elemesi.
     */
    public Set<String> extractKeywords(String text) {
        if (text == null) {
            return Set.of();
        }
        // Locale.ROOT: "JAVA" -> "java" (Türkçe locale'de "I" -> "ı" olurdu); "İ" önceden "i" yapılır.
        String normalized = text.replace('İ', 'i').toLowerCase(Locale.ROOT);

        Set<String> keywords = new LinkedHashSet<>();
        Arrays.stream(NON_WORD.split(normalized))
                .map(token -> LEADING_SYMBOLS.matcher(token).replaceFirst(""))
                .filter(token -> token.length() >= MIN_KEYWORD_LENGTH)
                .filter(token -> HAS_LETTER_OR_DIGIT.matcher(token).matches())
                .filter(token -> !STOP_WORDS.contains(token))
                .forEach(keywords::add);
        return keywords;
    }

    private static void requireText(String text, String fieldName) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(fieldName + " boş olamaz.");
        }
    }
}
