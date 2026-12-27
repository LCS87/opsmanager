package com.opsmanager.organizations.infrastructure.persistence;

import com.opsmanager.organizations.domain.model.Department;
import com.opsmanager.organizations.domain.port.DepartmentRepository;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** Adaptador JPA da porta {@link DepartmentRepository}. */
@Repository
public class JpaDepartmentRepository implements DepartmentRepository {

    private final DepartmentJpaRepository repository;

    public JpaDepartmentRepository(DepartmentJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Department> findById(UUID organizationId, UUID id) {
        return repository
                .findByIdAndOrganizationId(id, organizationId)
                .map(JpaDepartmentRepository::toDomain);
    }

    @Override
    public List<Department> findByOrganization(UUID organizationId, Boolean active, String q) {
        String needle = q == null ? null : q.toLowerCase(Locale.ROOT);
        return repository.findByOrganizationIdOrderByNameAsc(organizationId).stream()
                .filter(entity -> active == null || entity.isActive() == active)
                .filter(entity ->
                        needle == null
                                || entity.getName().toLowerCase(Locale.ROOT).contains(needle))
                .map(JpaDepartmentRepository::toDomain)
                .toList();
    }

    @Override
    public Optional<Department> findByOrganizationAndNameIgnoreCase(
            UUID organizationId, String name) {
        return repository
                .findByOrganizationIdAndNameIgnoreCase(organizationId, name)
                .map(JpaDepartmentRepository::toDomain);
    }

    @Override
    public Department save(Department department) {
        DepartmentEntity entity =
                repository
                        .findByIdAndOrganizationId(department.id(), department.organizationId())
                        .orElseGet(() -> {
                            DepartmentEntity created = new DepartmentEntity(department.id());
                            created.setOrganizationId(department.organizationId());
                            return created;
                        });
        entity.setName(department.name());
        entity.setActive(department.active());
        entity.setCreatedAt(department.createdAt());
        entity.setUpdatedAt(department.updatedAt());
        return toDomain(repository.save(entity));
    }

    private static Department toDomain(DepartmentEntity e) {
        return Department.reconstitute(
                e.getId(),
                e.getOrganizationId(),
                e.getName(),
                e.isActive(),
                e.getCreatedAt(),
                e.getUpdatedAt());
    }
}
