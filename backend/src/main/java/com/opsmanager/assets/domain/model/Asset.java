package com.opsmanager.assets.domain.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Entidade JPA de Ativo.
 * Filtrada automaticamente pelo Hibernate @TenantId (organization_id).
 * @see <a href="adr/0003-multi-tenancy-shared-schema-com-tenant-id.md">ADR-0003</a>
 */
@Entity
@Table(name = "assets")
public class Asset {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "code", nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "type", nullable = false, length = 30)
    private String type;

    @Column(name = "criticality", nullable = false, length = 20)
    private String criticality;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "serial_number", length = 50)
    private String serialNumber;

    @Column(name = "location", length = 100)
    private String location;

    @Column(name = "acquired_on")
    private LocalDate acquiredOn;

    @Column(name = "warranty_until")
    private LocalDate warrantyUntil;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "department_id")
    private UUID departmentId;

    @Column(name = "custodian_id")
    private UUID custodianId;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "updated_at", nullable = false)
    private LocalDate updatedAt;

    @Column(name = "version", nullable = false)
    private Long version;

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

    public LocalDate getAcquiredOn() { return acquiredOn; }

    public void setAcquiredOn(LocalDate acquiredOn) { this.acquiredOn = acquiredOn; }

    public LocalDate getWarrantyUntil() { return warrantyUntil; }

    public void setWarrantyUntil(LocalDate warrantyUntil) { this.warrantyUntil = warrantyUntil; }

    public String getNotes() { return notes; }

    public void setNotes(String notes) { this.notes = notes; }

    public UUID getOrganizationId() { return organizationId; }

    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getDepartmentId() { return departmentId; }

    public void setDepartmentId(UUID departmentId) { this.departmentId = departmentId; }

    public UUID getCustodianId() { return custodianId; }

    public void setCustodianId(UUID custodianId) { this.custodianId = custodianId; }

    public UUID getCreatedBy() { return createdBy; }

    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }

    public LocalDate getUpdatedAt() { return updatedAt; }

    public void setUpdatedAt(LocalDate updatedAt) { this.updatedAt = updatedAt; }

    public Long getVersion() { return version; }

    public void setVersion(Long version) { this.version = version; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Asset asset = (Asset) o;
        return Objects.equals(id, asset.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Asset{" +
                "id=" + id +
                ", code='" + code + '\'' +
                ", name='" + name + '\'' +
                '}';
    }
}