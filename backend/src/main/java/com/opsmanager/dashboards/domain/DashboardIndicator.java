package com.opsmanager.dashboards.domain;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Indicador de dashboard para exibição em cards.
 * Cada um representa um métrico agregado (pendências, atraso, TFR, MTTR, etc.).
 */
public class DashboardIndicator {

    private final String id;
    private final String label;
    private final String value;
    private final String subtitle;
    private final String criticality; // "high", "medium", "low" ou cores
    private final String trend; // "up", "down", "stable" ou seta
    private final boolean isPositive; // whether higher is better

    public DashboardIndicator(String id, String label, String value, String subtitle, String criticality, String trend, boolean isPositive) {
        this.id = id;
        this.label = label;
        this.value = value;
        this.subtitle = subtitle;
        this.criticality = criticality;
        this.trend = trend;
        this.isPositive = isPositive;
    }

    // Getters
    public String getId() { return id; }
    public String getLabel() { return label; }
    public String getValue() { return value; }
    public String getSubtitle() { return subtitle; }
    public String getCriticality() { return criticality; }
    public String getTrend() { return trend; }
    public boolean isPositive() { return isPositive; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DashboardIndicator that = (DashboardIndicator) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "DashboardIndicator{" +
                "id='" + id + '\'' +
                ", label='" + label + '\'' +
                ", value='" + value + '\'' +
                '}';
    }
}