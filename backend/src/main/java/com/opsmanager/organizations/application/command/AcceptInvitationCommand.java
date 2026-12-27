package com.opsmanager.organizations.application.command;

/** Aceite público de convite: token em texto puro, nome e senha (usados se o usuário for novo). */
public record AcceptInvitationCommand(String token, String name, String password) {}
