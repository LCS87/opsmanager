package com.opsmanager.organizations.application.command;

import java.util.UUID;

/** Alteração parcial de membro: papel, departamento e/ou status (campos nulos não mudam). */
public record UpdateMemberCommand(String role, UUID departmentId, String status) {}
