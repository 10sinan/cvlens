package com.cvlens.agent;

import java.util.List;

/**
 * Bir senaryodan sonra sayfada ve veritabanında görülenler.
 *
 * @param crash   sayfa beklenen biçimde açılmadıysa açıklaması, yoksa null
 * @param error   gösterilen hata mesajı, yoksa null
 * @param score   gösterilen uyum yüzdesi, sonuç yoksa null
 * @param newRows geçmişe eklenen kayıt sayısı
 * @param logs    senaryo sırasında yazılan WARN/ERROR satırları
 */
record Observation(String crash, String error, Integer score, List<String> matched, List<String> missing,
                   boolean generalNote, boolean aiNotice, long newRows, String logs) {

    static Observation crashed(String description, long newRows, String logs) {
        return new Observation(description, null, null, List.of(), List.of(), false, false, newRows, logs);
    }
}
