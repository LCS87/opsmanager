package com.opsmanager.auth.application.port.out;

import java.util.UUID;

/** Resumo da organização recém-registrada. */
public record RegisteredOrganization(UUID id, String name, String slug) {}
