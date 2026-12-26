package com.cvlens.service;

import java.util.List;

/**
 * Saf puanlama sonucu (veritabanından bağımsız).
 *
 * @param matchScore      0-100 arası uyum yüzdesi
 * @param matchedKeywords ilanda geçen ve CV'de bulunan anahtar kelimeler (beceriler)
 * @param missingKeywords ilanda geçen ama CV'de bulunmayan anahtar kelimeler (beceriler)
 * @param generalWords    ilanda yeterince beceri bulunamadığı için genel kelimeler puanlandıysa true
 */
public record ScoreResult(int matchScore, List<String> matchedKeywords, List<String> missingKeywords,
                          boolean generalWords) {
}
