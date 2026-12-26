package com.opsmanager.shared.domain;

import java.time.Instant;

/** Evento de domínio: algo relevante que aconteceu em um agregado. */
public interface DomainEvent {

    Instant occurredAt();
}
