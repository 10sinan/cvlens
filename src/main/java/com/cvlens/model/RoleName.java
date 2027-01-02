package com.cvlens.model;

public enum RoleName {
    ADAY("Aday"),
    IK("İK"),
    ADMIN("Yönetici");

    private final String label;

    RoleName(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
