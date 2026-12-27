package com.opsmanager.serviceorders.domain.model;

/**
 * Estados da máquina de estados da Ordem de Serviço.
 * Definição das transições válidas e regras de propriedade.
 * @see <a href="adr/0007-dashboard-com-read-models-e-cache.md">ADR-0007</a>
 */
public enum OrderStatus {

    OPEN("Aberto"),
    IN_PROGRESS("Em andamento"),
    WAITING("Aguardando"),
    RESOLVED("Resolvido"),
    CLOSED("Fechado"),
    CANCELED("Cancelado");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    @Override
    public String toString() {
        return name().toLowerCase().replace("_", " ");
    }

    // Métodos auxiliados para transições (podem ser movidos para o agregado)
    public boolean canStart() {
        return this == OPEN;
    }

    public boolean canWait() {
        return this == OPEN || this == IN_PROGRESS;
    }

    public boolean canResume() {
        return this == WAITING;
    }

    public boolean canResolve() {
        return this == IN_PROGRESS || this == WAITING;
    }

    public boolean canClose() {
        return this == IN_PROGRESS || this == RESOLVED || this == CANCELED;
    }

    public boolean canReopen() {
        return this == CLOSED;
    }

    public boolean canCancel() {
        return this == OPEN || this == IN_PROGRESS || this == WAITING;
    }
}