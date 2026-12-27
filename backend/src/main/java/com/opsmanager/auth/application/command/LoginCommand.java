package com.opsmanager.auth.application.command;

/** Credenciais de login. */
public record LoginCommand(String email, String password) {}
