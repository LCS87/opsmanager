package com.opsmanager.shared.presentation.error;

/** Detalhe de um campo inválido em respostas de validação. */
public record FieldViolation(String field, String message) {}
