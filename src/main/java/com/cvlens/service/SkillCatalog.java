package com.cvlens.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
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
    private static final String ANY_SUFFIX = "*";
    private static final String IMPLIES = "=>";

    /** E-posta ve web adresleri: "ik@oracle.com" Oracle becerisi değildir. */
    private static final Pattern ADDRESS = Pattern.compile(
            "(?<![^\\s\\p{Z},;|()<>@])[^\\s\\p{Z},;|()<>@]++@[^\\s\\p{Z},;|()<>]*+"
                    + "|(?:https?://|www\\.)[^\\s\\p{Z},;|()<>]*+",
            Pattern.CASE_INSENSITIVE);
    /** Baştaki nokta kelime ayırıcısı sayılıp kaybolmasın; "net maaş" ve "site.net" .NET değildir. */
    private static final Pattern DOT_NET = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(asp|ado|vb)?\\.net(?=core|framework|\\P{L}|$)", Pattern.CASE_INSENSITIVE);
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N}+#]*+");
    /** Çok kelimeli adın kelimeleri arasında bulunabilenler; virgül iki ayrı beceri demektir. */
    private static final Pattern NAME_GAP = Pattern.compile("[\\s\\p{Z}\\-./]++");
    /** Yeni satırda "- " ile başlayan liste maddesi ayrı beceridir. */
    private static final Pattern LIST_ITEM = Pattern.compile("\\R[\\s\\p{Z}]*-[\\s\\p{Z}]");
    private static final int MAX_NAME_GAP = 20;
    /** Gerçek yazıda olmayan uzun işaret dizileri; birleştirilmeleri uzunluğun karesiyle yavaşlar. */
    private static final Pattern MARK_RUN = Pattern.compile("\\p{M}{5,}+");
    private static final Pattern TRAILING_PLUS = Pattern.compile("(?<!\\+)\\++$");
    /** "Java17", "Java17+" */
    private static final Pattern VERSION_SUFFIX = Pattern.compile("(?<!\\p{N})\\p{N}++\\+*+$");

    private enum LetterCase { LOWER, CAPITALIZED, UPPER }

    /**
     * Listedeki bir yazım.
     *
     * @param skill       null ise bu kalıp beceri değildir ("go beyond")
     * @param minimumCase ilanda beceri sayılması için ilk kelimesinin yazımı ("Go", "REST")
     */
    private record Entry(String skill, LetterCase minimumCase) {
    }

    /** @param joined önceki kelimeyle aynı ada ait olabilir (arada virgül vb. yok) */
    private record Word(String text, LetterCase letterCase, boolean joined) {
    }

    private final Map<String, Entry> entries = new HashMap<>();
    private final Set<String> knownWords = new HashSet<>();
    /** Türkçe ek alabilen kelimeler: "mikroservis*" yazımı "mikroservise", "mikroservislerin" için de geçerlidir. */
    private final Set<String> stems = new HashSet<>();
    /** Beceri -> onu bilenin mutlaka bildiği beceriler; yalnızca doğrudan ilişkiler. */
    private final Map<String, List<String>> implied = new HashMap<>();
    private int longestName;

    public SkillCatalog() {
        this(readList());
    }

    SkillCatalog(List<String> lines) {
        List<String> rules = lines.stream().filter(line -> !line.isBlank() && !line.startsWith(COMMENT)).toList();
        for (String line : rules) {
            if (line.startsWith(IGNORED)) {
                addNames(null, line.substring(IGNORED.length()));
            } else {
                addNames(skillOf(line), line.split(IMPLIES)[0]);
            }
        }
        // Hedefler listede daha sonra gelebilir; bu yüzden ilişkiler tüm adlar okununca eklenir.
        Set<String> skills = entries.values().stream().map(Entry::skill).collect(Collectors.toSet());
        rules.stream().filter(line -> line.contains(IMPLIES)).forEach(line -> addImplications(line, skills));
    }

    /**
     * İlanın istediği beceriler. En uzun ad geçerlidir: "Spring Boot" ayrıca "Spring" istemez.
     * "Go", "REST" gibi sıradan anlamı da olan adlar ancak listede istenen büyük harfle yazılmışsa sayılır.
     */
    public Set<String> requiredBy(String jobText) {
        return skillsIn(words(jobText, this::toKnownWord), false);
    }

    /**
     * Adayın sahip olduğu beceriler. Becerinin adındaki beceriler ("Spring Boot" bilen "Spring" de bilir) ve listede
     * "=>" ile gösterilenler ("Spring" bilen "Java" da bilir) zincirleme sayılır.
     * Büyük harf aranmaz; "java, go" yazan adaya "go eksik" denmez.
     */
    public Set<String> foundIn(String cvText) {
        Set<String> skills = new LinkedHashSet<>();
        Deque<String> pending = new ArrayDeque<>(skillsIn(words(cvText, this::toKnownWord), true));
        while (!pending.isEmpty()) {
            String skill = pending.remove();
            if (skills.add(skill)) {
                pending.addAll(skillsInName(skill));
                pending.addAll(implied.getOrDefault(skill, List.of()));
            }
        }
        return skills;
    }

    /** @param candidate metin CV ise true; harf koşulu yalnızca ilanda ve sıradan kalıplarda aranır */
    private Set<String> skillsIn(List<Word> words, boolean candidate) {
        Set<String> skills = new LinkedHashSet<>();
        int start = 0;
        while (start < words.size()) {
            LetterCase letterCase = words.get(start).letterCase();
            boolean checkCase = !candidate;
            int next = start + 1;
            for (String name : namesAt(words, start).reversed()) {
                Entry entry = entries.get(name);
                if (entry == null) {
                    continue;
                }
                if (entry.skill() == null && candidate && letterCase != LetterCase.LOWER) {
                    // CV'de "Excel at a bank" büyük olasılıkla becerinin kendisidir, "Solid experience" değildir.
                    checkCase = true;
                    continue;
                }
                if (checkCase && letterCase.compareTo(entry.minimumCase()) < 0) {
                    continue;
                }
                if (entry.skill() != null) {
                    skills.add(entry.skill());
                }
                next = start + name.split(" ").length;
                break;
            }
            start = next;
        }
        return skills;
    }

    private List<String> skillsInName(String skill) {
        List<String> skills = new ArrayList<>();
        List<Word> words = words(skill, UnaryOperator.identity());
        for (int start = 0; start < words.size(); start++) {
            for (String name : namesAt(words, start)) {
                Entry entry = entries.get(name);
                if (entry != null && entry.skill() != null) {
                    skills.add(entry.skill());
                }
            }
        }
        return skills;
    }

    /** Satırın ekranda görünen adı. */
    private static String skillOf(String line) {
        return withoutMark(line.split(IMPLIES)[0].split("\\|")[0].strip());
    }

    private void addImplications(String line, Set<String> skills) {
        String targets = line.substring(line.indexOf(IMPLIES) + IMPLIES.length());
        List<String> known = Arrays.stream(targets.split(",", -1)).map(String::strip).toList();
        if (!skills.containsAll(known)) {
            throw new IllegalStateException("Beceri listesinde olmayan bir beceriye işaret eden satır: " + line);
        }
        implied.put(skillOf(line), known);
    }

    private void addNames(String skill, String line) {
        for (String part : line.split("\\|", -1)) {
            String name = part.strip();
            List<Word> words = words(withoutMark(name), UnaryOperator.identity());
            if (words.isEmpty()) {
                throw new IllegalStateException("Beceri listesinde boş ad var: " + line);
            }
            String key = words.stream().map(Word::text).collect(Collectors.joining(" "));
            Entry entry = new Entry(skill, minimumCase(name));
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

    /** "?Go" büyük harfle başlamalı, "??REST" tümüyle büyük harf olmalıdır. */
    private static LetterCase minimumCase(String name) {
        return LetterCase.values()[name.length() - withoutMark(name).length()];
    }

    private static String withoutMark(String name) {
        return name.substring(name.startsWith("??") ? 2 : name.startsWith("?") ? 1 : 0);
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
        // PDF'ler "ğ" harfini "g" + işaret olarak verebilir; NFC tek harfe birleştirir.
        String composed = Normalizer.normalize(MARK_RUN.matcher(text).replaceAll(""), Normalizer.Form.NFC);
        String cleaned = DOT_NET.matcher(ADDRESS.matcher(composed).replaceAll(" , ")).replaceAll("$1 dotnet ");
        List<Word> words = new ArrayList<>();
        Matcher matcher = WORD.matcher(cleaned);
        int previousEnd = 0;
        while (matcher.find()) {
            boolean joined = isNameGap(cleaned, previousEnd, matcher.start());
            String original = matcher.group();
            words.add(new Word(spelling.apply(toLowerCase(original)), letterCase(original), joined));
            previousEnd = matcher.end();
        }
        return words;
    }

    private static boolean isNameGap(String text, int start, int end) {
        if (end - start > MAX_NAME_GAP) {
            return false;
        }
        String gap = text.substring(start, end);
        return NAME_GAP.matcher(gap).matches() && !LIST_ITEM.matcher(gap).find();
    }

    private static LetterCase letterCase(String word) {
        if (!Character.isUpperCase(word.charAt(0))) {
            return LetterCase.LOWER;
        }
        return word.chars().anyMatch(Character::isLowerCase) ? LetterCase.CAPITALIZED : LetterCase.UPPER;
    }

    /** Küçük harf; "ı" ile "i" bir sayılır, çünkü "TASARIM" küçültülünce Türkçe mi İngilizce mi olduğu bilinmez. */
    static String toLowerCase(String word) {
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
