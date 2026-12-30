package com.cvlens.agent;

import java.util.ArrayList;
import java.util.List;

/**
 * Girdi ne olursa olsun doğru kalması gereken kurallar. CI'ı yalnızca bunların ihlali durdurur:
 * yapay zekânın beklentisi yanlış olabilir, bu kurallar ise gereksinimlerden (G1-G4, G10) gelir.
 */
final class Invariants {

    private Invariants() {
    }

    static List<String> violations(Scenario scenario, Observation seen) {
        if (seen.crash() != null) {
            return List.of("Sayfa çöktü veya yanıt vermedi: " + seen.crash());
        }
        List<String> violations = new ArrayList<>();
        boolean hasResult = seen.score() != null;
        boolean hasError = seen.error() != null;
        if (hasResult == hasError) {
            violations.add("Sonuç ve hata mesajından tam olarak biri gösterilmeli (G3).");
        }
        if (hasResult && (isMeaningless(scenario.cvText()) || isMeaningless(scenario.jobText()))) {
            violations.add("Boş veya anlamsız girdiye hata yerine sonuç gösterildi (G3).");
        }
        int expectedRows = hasResult ? 1 : 0;
        if (seen.newRows() != expectedRows) {
            violations.add("Analiz geçmişine %d kayıt eklenmeliydi, %d eklendi (G3, G4)."
                    .formatted(expectedRows, seen.newRows()));
        }
        if (hasResult) {
            checkResult(scenario, seen, violations);
        }
        return violations;
    }

    /** Boş ya da yalnızca boşluk, noktalama ve simgeden oluşan metin. */
    private static boolean isMeaningless(String text) {
        return text.codePoints().noneMatch(Character::isLetterOrDigit);
    }

    private static void checkResult(Scenario scenario, Observation seen, List<String> violations) {
        int score = seen.score();
        if (score < 0 || score > 100) {
            violations.add("Puan 0-100 dışında: " + score + " (G1).");
        } else if (seen.missing().isEmpty() && score != 100 || seen.matched().isEmpty() && score != 0) {
            violations.add("Puan (%d) eşleşen/eksik listeleriyle çelişiyor (G1, G2).".formatted(score));
        }
        List<String> inBoth = seen.matched().stream().filter(seen.missing()::contains).toList();
        if (!inBoth.isEmpty()) {
            violations.add("Hem eşleşen hem eksik görünen beceriler: " + inBoth + " (G2).");
        }
        // Test ortamında uygulamanın Gemini anahtarı yoktur; kullanıcı bunun nedenini görmelidir.
        if (scenario.useAi() && !seen.aiNotice()) {
            violations.add("Gemini'ye ulaşılamadığı hâlde yapay zekâ notu gösterilmedi (G10).");
        }
    }
}
