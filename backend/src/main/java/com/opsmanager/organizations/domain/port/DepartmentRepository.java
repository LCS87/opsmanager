package com.opsmanager.organizations.domain.port;

import com.opsmanager.organizations.domain.model.Department;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Porta de persistência de departamentos (sempre com filtro explícito de organização). */
public interface DepartmentRepository {

    Optional<Department> findById(UUID organizationId, UUID id);

    /** Lista departamentos da organização ordenados por nome, com filtros opcionais. */
    List<Department> findByOrganization(UUID organizationId, Boolean active, String q);

    Optional<Department> findByOrganizationAndNameIgnoreCase(UUID organizationId, String name);

    Department save(Department department);
}
