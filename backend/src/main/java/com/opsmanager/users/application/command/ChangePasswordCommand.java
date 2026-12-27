package com.opsmanager.users.application.command;

/** Troca da própria senha. */
public record ChangePasswordCommand(String currentPassword, String newPassword) {}
