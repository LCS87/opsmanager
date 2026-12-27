package com.opsmanager.assets.domain.vo;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Value Object de apoio para transferência de dados de ativo (DTO de domínio).
 * Campos de data e UUID são recebidos como String do controller e convertidos aqui.
 */
public class AssetVo {

    private Long id;
    private String code;
    private String name;
    private String type;
    private String criticality;
    private String status;
    private String serialNumber;
    private String location;
    private String acquiredOn;  // String "yyyy-MM-dd" ou null
    private String warrantyUntil;  // String "yyyy-MM-dd" ou null
    private String notes;
    private String organizationId;  // String UUID ou null
    private String departmentId;  // String UUID ou null
    private String custodianId;  // String UUID ou null
    private String createdBy;  // String UUID ou null
    private String updatedAt;  // String "yyyy-MM-dd" ou null
    private Long version;

    // Construtor vazio
    public AssetVo() {}

    // Getters e setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getCriticality() { return criticality; }
    public void setCriticality(String criticality) { this.criticality = criticality; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getSerialNumber() { return serialNumber; }
    public void setSerialNumber(String serialNumber) { this.serialNumber = serialNumber; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public String getAcquiredOn() { return acquiredOn; }
    public void setAcquiredOn(String acquiredOn) { this.acquiredOn = acquiredOn; }

    public String getWarrantyUntil() { return warrantyUntil; }
    public void setWarrantyUntil(String warrantyUntil) { this.warrantyUntil = warrantyUntil; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public String getOrganizationId() { return organizationId; }
    public void setOrganizationId(String organizationId) { this.organizationId = organizationId; }

    public String getDepartmentId() { return departmentId; }
    public void setDepartmentId(String departmentId) { this.departmentId = departmentId; }

    public String getCustodianId() { return custodianId; }
    public void setCustodianId(String custodianId) { this.custodianId = custodianId; }

    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AssetVo assetVo = (AssetVo) o;
        return Objects.equals(id, assetVo.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "AssetVo{" +
                "id=" + id +
                ", code='" + code + '\'' +
                ", name='" + name + '\'' +
                '}';
    }
}