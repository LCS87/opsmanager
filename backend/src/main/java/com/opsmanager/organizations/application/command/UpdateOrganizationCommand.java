package com.opsmanager.organizations.application.command;

/** Atualização dos dados da organização (campos nulos não são alterados). */
public record UpdateOrganizationCommand(String name, String document, String timezone) {}
