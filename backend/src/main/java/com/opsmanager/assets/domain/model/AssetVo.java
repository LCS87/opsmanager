package com.opsmanager.assets.domain.vo;

/**
 * Value Object de apoio para transferência de dados de ativo (DTO de domínio).
 */
public record AssetVo(
        Long id,
        String code,
        String name,
        String type,
        String criticality,
        String status,
        String serialNumber,
        String location,
        LocalDate acquiredOn,
        LocalDate warrantyUntil,
        String notes,
        UUID organizationId,
        UUID departmentId,
        UUID custodianId,
        UUID createdBy,
        LocalDate updatedAt,
        Long version
) {
}