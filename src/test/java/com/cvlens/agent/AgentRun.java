package com.cvlens.agent;

import java.util.List;

/**
 * Ajanın bir çalışmasının sonucu ve Türkçe raporu.
 *
 * @param plannedBy      senaryoları üreten model; yedek senaryolar kullanıldıysa null
 * @param planProblem    modelden plan alınamamasının nedeni, yoksa null
 * @param interpretation modelin sonuç yorumu, alınamadıysa null
 */
record AgentRun(String plannedBy, String planProblem, List<String> gaps, List<Result> results,
                Interpretation interpretation) {

    record Result(Scenario scenario, Observation seen, List<String> violations) {

        boolean expectationMet() {
            return scenario.expected().isMetBy(seen);
        }

        private String verdict() {
            if (!violations.isEmpty()) {
                return "❌ Hata";
            }
            return expectationMet() ? "✅ Geçti" : "⚠️ Şüpheli";
        }
    }

    record Interpretation(String summary, List<String> findings) {
    }

    boolean plannedByAi() {
        return plannedBy != null;
    }

    boolean hasViolations() {
        return results.stream().anyMatch(result -> !result.violations().isEmpty());
    }

    String toMarkdown() {
        StringBuilder md = new StringBuilder("## 🤖 AI Agent Test Raporu\n\n");
        md.append(plannedByAi()
                ? "Senaryoları üreten model: `" + plannedBy + "`\n\n"
                : "> **AI kullanılamadı:** " + safe(planProblem) + ". Depodaki yedek senaryolar çalıştırıldı.\n\n");

        md.append("| No | Gereksinim | Senaryo | Beklenen | Görülen | Sonuç |\n|---|---|---|---|---|---|\n");
        for (int i = 0; i < results.size(); i++) {
            Result result = results.get(i);
            md.append("| S%d | %s | %s | %s | %s | %s |\n".formatted(i + 1, result.scenario().requirementId(),
                    safe(result.scenario().title()), result.scenario().expected(), safe(describe(result.seen())),
                    result.verdict()));
        }
        md.append("\n❌ Hata: uygulama bir kuralı ihlal etti, CI durur. ")
                .append("⚠️ Şüpheli: yalnızca senaryoyu yazanın beklentisi tutmadı, elle bakılmalı; CI durmaz.\n");

        if (hasViolations()) {
            md.append("\n### Kural ihlalleri\n\n");
            for (int i = 0; i < results.size(); i++) {
                for (String violation : results.get(i).violations()) {
                    md.append("- **S").append(i + 1).append(":** ").append(safe(violation)).append('\n');
                }
            }
        }
        if (interpretation != null) {
            md.append("\n### Yapay zekânın yorumu\n\n").append(safe(interpretation.summary())).append('\n');
            appendList(md, interpretation.findings());
        } else if (plannedByAi()) {
            md.append("\nYapay zekânın sonuç yorumu alınamadı; yukarıdaki sonuçlar bundan etkilenmez.\n");
        }
        if (!gaps.isEmpty()) {
            md.append("\n### Mevcut testlerde görülen eksikler (yapay zekâ önerisi)\n");
            appendList(md, gaps);
        }
        return md.toString();
    }

    private static void appendList(StringBuilder md, List<String> items) {
        md.append('\n');
        items.forEach(item -> md.append("- ").append(safe(item)).append('\n'));
    }

    private static String describe(Observation seen) {
        if (seen.crash() != null) {
            return "Çöktü: " + seen.crash();
        }
        if (seen.error() != null) {
            return "Hata: " + seen.error();
        }
        return "%" + seen.score() + (seen.generalNote() ? ", genel kelime notu" : "");
    }

    /** Model metni tabloyu bozamasın, rapora HTML ekleyemesin. */
    private static String safe(String text) {
        return text.replaceAll("\\s+", " ").strip()
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("|", "\\|");
    }
}
