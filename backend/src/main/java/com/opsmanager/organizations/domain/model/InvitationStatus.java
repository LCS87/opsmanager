package com.opsmanager.organizations.domain.model;

/** Status derivado de um convite (calculado a partir de acceptedAt, revokedAt e expiresAt). */
public enum InvitationStatus {
    PENDING,
    ACCEPTED,
    REVOKED,
    EXPIRED
}
