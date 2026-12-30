package com.cvlens.agent;

/**
 * Ajanın tarayıcıda deneyeceği tek senaryo. Yapay zekâ yalnızca bu alanları doldurabilir;
 * adres, seçici (selector) veya komut veremez.
 */
record Scenario(String title, String requirementId, String cvText, String jobText, boolean useAi,
                Expectation expected) {
}
