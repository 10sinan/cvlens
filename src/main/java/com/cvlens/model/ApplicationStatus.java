package com.cvlens.model;

public enum ApplicationStatus {
    YENI("Yeni"),
    INCELENIYOR("İnceleniyor"),
    KABUL("Kabul edildi"),
    RET("Reddedildi");

    private final String label;

    ApplicationStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
