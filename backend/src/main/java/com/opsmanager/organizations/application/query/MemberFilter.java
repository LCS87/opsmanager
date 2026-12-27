package com.opsmanager.organizations.application.query;

import java.util.UUID;

/** Filtros opcionais da listagem de membros. */
public record MemberFilter(String role, String status, UUID departmentId, String q) {}
