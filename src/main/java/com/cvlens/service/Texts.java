package com.cvlens.service;

/** Formlardan gelen kısa metinlerin ortak denetimi. */
final class Texts {

    private Texts() {
    }

    /** @throws IllegalArgumentException metin boşsa veya {@code maxLength} karakterden uzunsa */
    static String require(String value, String fieldName, int maxLength) {
        String text = value == null ? "" : value.strip();
        if (text.isEmpty() || text.length() > maxLength) {
            throw new IllegalArgumentException(
                    fieldName + " boş olamaz ve en fazla " + maxLength + " karakter olabilir.");
        }
        return text;
    }
}
