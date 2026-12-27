package com.opsmanager.organizations.application.query;

import java.time.Instant;
import java.util.UUID;

/** Departamento da organização. */
public record DepartmentView(
        UUID id, String name, boolean active, Instant createdAt, Instant updatedAt) {}
