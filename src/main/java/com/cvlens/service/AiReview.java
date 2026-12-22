package com.cvlens.service;

import java.util.List;

/**
 * Yapay zekâ değerlendirmesinin sonucu: ya puan ve öneriler, ya da neden alınamadığı.
 *
 * @param score             0-100 arası uygunluk puanı; değerlendirme alınamadıysa null
 * @param suggestions       CV'yi iyileştirme önerileri, her biri tek satır
 * @param unavailableReason değerlendirme alınamadıysa kullanıcıya gösterilecek neden, alındıysa null
 */
public record AiReview(Integer score, List<String> suggestions, String unavailableReason) {

    static AiReview completed(int score, List<String> suggestions) {
        return new AiReview(score, List.copyOf(suggestions), null);
    }

    static AiReview unavailable(String reason) {
        return new AiReview(null, List.of(), reason);
    }
}
