package com.cvlens.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

/**
 * Metinde geçen bilişim becerilerini {@code skills.txt} listesine göre bulur. Dosya biçimi dosyanın başında anlatılır.
 *
 * <p>Beceriler listedeki ilk adlarıyla (ör. "k8s" için "kubernetes") ve metindeki sırayla döner.
 */
@Component
public class SkillCatalog {

    private static final String LIST_FILE = "/skills.txt";
    private static final String COMMENT = "#";
    private static final String IGNORED = "!";
    private static final String AMBIGUOUS = "?";
    private static final String ANY_SUFFIX = "*";

    /** E-posta ve web adresleri: "ik@oracle.com" Oracle becerisi değildir. */
    private static final Pattern ADDRESS = Pattern.compile(
            "(?<![^\\s,;|()<>@])[^\\s,;|()<>@]++@[^\\s,;|()<>]*+|(?:https?://|www\\.)[^\\s,;|()<>]*+",
            Pattern.CASE_INSENSITIVE);
    /** Baştaki nokta kelime ayırıcısı sayılıp kaybolmasın; "net maaş" ve "site.net" .NET değildir. */
    private static final Pattern DOT_NET = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(asp|ado|vb)?\\.net(?!\\p{L})", Pattern.CASE_INSENSITIVE);
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N}+#]*+");
    /** Çok kelimeli adın kelimeleri arasında bulunabilenler; virgül iki ayrı beceri demektir. */
    private static final Pattern NAME_GAP = Pattern.compile("[\\s\\p{Z}\\-./]++");
    private static final Pattern TRAILING_PLUS = Pattern.compile("(?<!\\+)\\++$");
    /** "Java17", "Java17+" */
    private static final Pattern VERSION_SUFFIX = Pattern.compile("(?<!\\p{N})\\p{N}++\\+*+$");

    /** Listedeki bir yazım. {@code skill} null ise bu kalıp beceri değildir ("go beyond"). */
    private record Entry(String skill, boolean ambiguous) {
    }

    /** @param joined önceki kelimeyle aynı ada ait olabilir (arada virgül vb. yok) */
    private record Word(String text, boolean capitalized, boolean joined) {
    }

    private final Map<String, Entry> entries = new HashMap<>();
    private final Set<String> knownWords = new HashSet<>();
    /** Türkçe ek alabilen kelimeler: "mikroservis*" yazımı "mikroservise", "mikroservislerin" için de geçerlidir. */
    private final Set<String> stems = new HashSet<>();
    private int longestName;

    public SkillCatalog() {
        this(readList());
    }

    SkillCatalog(List<String> lines) {
        for (String line : lines) {
            if (line.isBlank() || line.startsWith(COMMENT)) {
                continue;
            }
            if (line.startsWith(IGNORED)) {
                addNames(null, line.substring(IGNORED.length()));
            } else {
                addNames(withoutMark(line.split("\\|")[0].strip()), line);
            }
        }
    }

    /**
     * İlanın istediği beceriler. En uzun ad geçerlidir: "Spring Boot" ayrıca "Spring" istemez.
     * "Go", "Excel" gibi sıradan anlamı da olan adlar ancak büyük harfle başlıyorsa sayılır.
     */
    public Set<String> requiredBy(String jobText) {
        List<Word> words = words(jobText, this::toKnownWord);
        Set<String> skills = new LinkedHashSet<>();
        int start = 0;
        while (start < words.size()) {
            int next = start + 1;
            List<String> names = namesAt(words, start);
            for (int length = names.size(); length > 0; length--) {
                Entry entry = entries.get(names.get(length - 1));
                if (entry == null || (entry.ambiguous() && !words.get(start).capitalized())) {
                    continue;
                }
                if (entry.skill() != null) {
                    skills.add(entry.skill());
                }
                next = start + length;
                break;
            }
            start = next;
        }
        return skills;
    }

    /**
     * Adayın sahip olduğu beceriler. Uzun adın içindeki beceriler de sayılır: "Spring Boot" bilen "Spring" de bilir.
     * Büyük harf aranmaz; "java, go" yazan adaya "go eksik" denmez.
     */
    public Set<String> foundIn(String cvText) {
        List<Word> words = words(cvText, this::toKnownWord);
        Set<String> skills = new LinkedHashSet<>();
        int start = 0;
        while (start < words.size()) {
            int next = start + 1;
            List<String> names = namesAt(words, start);
            for (int length = names.size(); length > 0; length--) {
                Entry entry = entries.get(names.get(length - 1));
                if (entry == null) {
                    continue;
                }
                if (entry.skill() == null) {
                    next = start + length;
                    break;
                }
                skills.add(entry.skill());
            }
            start = next;
        }
        return skills;
    }

    private void addNames(String skill, String line) {
        for (String part : line.split("\\|", -1)) {
            String name = part.strip();
            List<Word> words = words(withoutMark(name), UnaryOperator.identity());
            if (words.isEmpty()) {
                throw new IllegalStateException("Beceri listesinde boş ad var: " + line);
            }
            String key = words.stream().map(Word::text).collect(Collectors.joining(" "));
            Entry entry = new Entry(skill, name.startsWith(AMBIGUOUS));
            Entry previous = entries.putIfAbsent(key, entry);
            if (previous != null && !entry.equals(previous)) {
                throw new IllegalStateException("Beceri listesinde aynı ad iki kez var: " + key);
            }
            words.forEach(word -> knownWords.add(word.text()));
            if (name.endsWith(ANY_SUFFIX)) {
                stems.add(words.getLast().text());
            }
            longestName = Math.max(longestName, words.size());
        }
    }

    private static String withoutMark(String name) {
        return name.startsWith(AMBIGUOUS) ? name.substring(AMBIGUOUS.length()) : name;
    }

    /** Verilen kelimeden başlayan bir, iki, ... kelimelik adaylar. */
    private List<String> namesAt(List<Word> words, int start) {
        List<String> names = new ArrayList<>();
        StringBuilder name = new StringBuilder();
        int end = Math.min(words.size(), start + longestName);
        for (int i = start; i < end; i++) {
            Word word = words.get(i);
            if (!knownWords.contains(word.text()) || (i > start && !word.joined())) {
                break;
            }
            names.add(name.append(i > start ? " " : "").append(word.text()).toString());
        }
        return names;
    }

    /** @param spelling küçük harfli kelimeyi listedeki yazımına çevirir */
    private static List<Word> words(String text, UnaryOperator<String> spelling) {
        String cleaned = DOT_NET.matcher(ADDRESS.matcher(text).replaceAll(" , ")).replaceAll("$1 dotnet ");
        List<Word> words = new ArrayList<>();
        Matcher matcher = WORD.matcher(cleaned);
        int previousEnd = 0;
        while (matcher.find()) {
            boolean joined = NAME_GAP.matcher(cleaned).region(previousEnd, matcher.start()).matches();
            String original = matcher.group();
            words.add(new Word(spelling.apply(toLowerCase(original)), Character.isUpperCase(original.charAt(0)), joined));
            previousEnd = matcher.end();
        }
        return words;
    }

    /** Küçük harf; "ı" ile "i" bir sayılır, çünkü "TASARIM" küçültülünce Türkçe mi İngilizce mi olduğu bilinmez. */
    private static String toLowerCase(String word) {
        return word.replace('İ', 'i').toLowerCase(Locale.ROOT).replace('ı', 'i');
    }

    /** Listede olmayan kelimeyi sondaki "+", Türkçe ek veya sürüm numarası olmadan arar ("es6+", "java17"). */
    private String toKnownWord(String word) {
        if (knownWords.contains(word)) {
            return word;
        }
        String withoutPlus = TRAILING_PLUS.matcher(word).replaceFirst("");
        if (knownWords.contains(withoutPlus)) {
            return withoutPlus;
        }
        return stems.stream().filter(word::startsWith).findFirst()
                .orElseGet(() -> VERSION_SUFFIX.matcher(word).replaceFirst(""));
    }

    private static List<String> readList() {
        try (InputStream in = SkillCatalog.class.getResourceAsStream(LIST_FILE)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Beceri listesi okunamadı: " + LIST_FILE, e);
        }
    }
}
