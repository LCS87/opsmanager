package com.opsmanager.organizations.application.command;

/** Atualização dos tempos-alvo de uma política de SLA. */
public record UpdateSlaPolicyCommand(Integer responseMinutes, Integer resolutionMinutes) {}
