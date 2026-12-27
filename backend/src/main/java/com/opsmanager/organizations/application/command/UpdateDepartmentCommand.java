package com.opsmanager.organizations.application.command;

/** Alteração parcial de departamento: renomear e/ou (des)ativar. */
public record UpdateDepartmentCommand(String name, Boolean active) {}
