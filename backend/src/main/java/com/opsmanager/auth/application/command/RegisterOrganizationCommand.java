package com.opsmanager.auth.application.command;

/** Cadastro de organização com primeiro administrador. */
public record RegisterOrganizationCommand(
        String organizationName,
        String document,
        String adminName,
        String adminEmail,
        String password) {}
