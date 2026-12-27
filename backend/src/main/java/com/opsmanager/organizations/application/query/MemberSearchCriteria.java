package com.opsmanager.organizations.application.query;

import java.util.UUID;

/** Critérios da consulta paginada de membros (o organizationId vem sempre do ator). */
public record MemberSearchCriteria(
        UUID organizationId,
        String role,
        String status,
        UUID departmentId,
        String q,
        int page,
        int size) {}
