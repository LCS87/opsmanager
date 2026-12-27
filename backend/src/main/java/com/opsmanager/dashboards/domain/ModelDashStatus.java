package com.opsmanager.dashboards.domain;

public enum ModelDashStatus {
    ACTIVE("Ativo"),
    INACTIVE("Inativo");

    private final String label;

    ModelDashStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    @Override
    public String toString() {
        return name().toLowerCase().replace("_", " ");
    }
}