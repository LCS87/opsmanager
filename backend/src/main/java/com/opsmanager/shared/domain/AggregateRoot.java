package com.opsmanager.shared.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Base para raízes de agregado. Registra eventos de domínio que serão publicados pela camada de
 * aplicação após a persistência bem-sucedida.
 *
 * @param <ID> tipo do identificador do agregado
 */
public abstract class AggregateRoot<ID> {

    private final transient List<DomainEvent> domainEvents = new ArrayList<>();

    public abstract ID id();

    protected void registerEvent(DomainEvent event) {
        domainEvents.add(Objects.requireNonNull(event, "event must not be null"));
    }

    /** Visão somente leitura dos eventos ainda não publicados. */
    public List<DomainEvent> domainEvents() {
        return Collections.unmodifiableList(domainEvents);
    }

    /** Retorna os eventos pendentes em uma cópia imutável e limpa a lista interna. */
    public List<DomainEvent> pullDomainEvents() {
        List<DomainEvent> events = List.copyOf(domainEvents);
        domainEvents.clear();
        return events;
    }
}
