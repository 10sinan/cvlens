package com.cvlens.agent;

/** Senaryoyu yazanın beklediği sonuç. */
enum Expectation {
    /** Hata mesajı gösterilir. */
    ERROR,
    /** Uyum yüzdesi gösterilir. */
    RESULT,
    /** Uyum yüzdesi, "genel kelime eşleşmesi" notuyla gösterilir. */
    GENERAL_NOTE;

    boolean isMetBy(Observation observation) {
        return switch (this) {
            case ERROR -> observation.error() != null;
            case RESULT -> observation.score() != null;
            case GENERAL_NOTE -> observation.score() != null && observation.generalNote();
        };
    }
}
