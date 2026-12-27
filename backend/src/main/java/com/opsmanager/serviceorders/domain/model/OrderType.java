package com.opsmanager.serviceorders.domain.model;

/**
 * Tipos de ordem de serviço (solicitação/OS).
 * Define a categoria e o comportamento inicial da OS.
 */
public enum OrderType {

    REQUEST("Solicitação"),
    CORRECTIVE("Corretiva"),
    PREVENTIVE("Preventiva"),
    INSPECTION("Inspeção"),
    MAINTENANCE("Manutenção"),
    RETIRE("Baixa/Retirada");

    private final String label;

    OrderType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    @Override
    public String toString() {
        return name().toLowerCase().replace("_", " ");
    }

    // Solicitantes são forçados a REQUEST em OPEN
    public static OrderType fromRequesterRole() {
        return REQUEST;
    }
}