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
 * CV ile iş ilanını anahtar kelime kesişimine göre puanlar.
 *
 * <p>Algoritma: her iki metin küçük harfe çevrilir, noktalama temizlenir ve stop-word'ler
 * elenir. İlandaki benzersiz anahtar kelimelerden CV'de geçenlerin oranı uyum yüzdesidir:
 * {@code round(eşleşen / ilan_anahtar_kelime_sayısı * 100)}.
 */
@Service
public class ScoringService {

    /** Harf, rakam, '+' ve '#' dışındaki her karakter ayırıcıdır ("c++", "c#" korunur). */
    private static final Pattern NON_WORD = Pattern.compile("[^\\p{L}\\p{N}+#]+");
    private static final Pattern LEADING_SYMBOLS = Pattern.compile("^[+#]+");
    private static final Pattern HAS_LETTER_OR_DIGIT = Pattern.compile(".*[\\p{L}\\p{N}].*");
    private static final int MIN_KEYWORD_LENGTH = 2;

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

    public ScoringService(AnalysisRepository analysisRepository) {
        this.analysisRepository = analysisRepository;
    }

    /**
     * Metinleri puanlar ve sonucu veritabanına kaydeder.
     *
     * @throws IllegalArgumentException metinlerden biri null/boşsa veya ilanda anahtar kelime yoksa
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

    /** Geçmiş analizler, en yenisi önce. */
    @Transactional(readOnly = true)
    public List<AnalysisRecord> findHistory() {
        return analysisRepository.findAllByOrderByCreatedAtDescIdDesc();
    }

    /**
     * Veritabanına dokunmadan puan hesaplar.
     *
     * @throws IllegalArgumentException metinlerden biri null/boşsa veya ilanda anahtar kelime yoksa
     */
    public ScoreResult score(String cvText, String jobDescriptionText) {
        requireText(cvText, "CV metni");
        requireText(jobDescriptionText, "İş ilanı metni");

        Set<String> jobKeywords = extractKeywords(jobDescriptionText);
        if (jobKeywords.isEmpty()) {
            throw new IllegalArgumentException("İş ilanında anlamlı bir anahtar kelime bulunamadı.");
        }
        Set<String> cvKeywords = extractKeywords(cvText);

        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String keyword : jobKeywords) {
            (cvKeywords.contains(keyword) ? matched : missing).add(keyword);
        }

        int score = (int) Math.round(matched.size() * 100.0 / jobKeywords.size());
        return new ScoreResult(score, List.copyOf(matched), List.copyOf(missing));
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
