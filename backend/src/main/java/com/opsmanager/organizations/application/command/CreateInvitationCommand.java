package com.opsmanager.organizations.application.command;

import java.util.UUID;

/** Criação de convite para um e-mail com papel e departamento opcional. */
public record CreateInvitationCommand(String email, String role, UUID departmentId) {}
