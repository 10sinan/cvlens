package com.cvlens.service;

import com.cvlens.model.AnalysisRecord;

/**
 * Bir analizin sonucu.
 *
 * @param record       kaydedilen analiz
 * @param aiNotice     istenen yapay zekâ değerlendirmesi alınamadıysa nedeni, aksi halde null
 * @param generalWords puan beceriler yerine genel kelimelerden hesaplandıysa true
 */
public record AnalysisOutcome(AnalysisRecord record, String aiNotice, boolean generalWords) {
}
