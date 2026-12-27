package com.opsmanager.auth.application.port.out;

import com.opsmanager.shared.domain.security.Role;
import java.util.UUID;

/** Membership ativa de um usuário em uma organização, com dados da organização para a sessão. */
public record MembershipSnapshot(
        UUID organizationId,
        String organizationName,
        String organizationSlug,
        Role role,
        UUID departmentId) {}
