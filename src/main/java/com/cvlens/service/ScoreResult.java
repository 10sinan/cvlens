package com.cvlens.service;

import java.util.List;

/**
 * Saf puanlama sonucu (veritabanından bağımsız).
 *
 * @param matchScore      0-100 arası uyum yüzdesi
 * @param matchedKeywords ilanda geçen ve CV'de bulunan anahtar kelimeler
 * @param missingKeywords ilanda geçen ama CV'de bulunmayan anahtar kelimeler
 */
public record ScoreResult(int matchScore, List<String> matchedKeywords, List<String> missingKeywords) {
}
