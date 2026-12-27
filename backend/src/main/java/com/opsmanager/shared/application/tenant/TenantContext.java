package com.opsmanager.shared.application.tenant;

import com.opsmanager.shared.application.security.Actor;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Contexto do tenant (organização) da requisição atual (ADR-0003). Populado pelo filtro de
 * autenticação e limpo ao final da requisição; lido pelo resolvedor de tenant do Hibernate.
 *
 * <p>Quando não há ator autenticado (endpoints públicos como registro, login, refresh e aceite de
 * convite), o identificador de tenant é {@link #ROOT_TENANT}, tratado como "root" pelo Hibernate:
 * os filtros automáticos de {@code @TenantId} ficam desativados e os casos de uso precisam
 * filtrar/atribuir a organização explicitamente.
 */
public final class TenantContext {

    /** Sentinela usada em sessões sem tenant (fluxos públicos de bootstrap/autenticação). */
    public static final UUID ROOT_TENANT = new UUID(0L, 0L);

    private static final ThreadLocal<Actor> CURRENT = new ThreadLocal<>();

    private TenantContext() {}

    public static void set(Actor actor) {
        CURRENT.set(Objects.requireNonNull(actor, "actor must not be null"));
    }

    public static Optional<Actor> current() {
        return Optional.ofNullable(CURRENT.get());
    }

    public static Actor require() {
        Actor actor = CURRENT.get();
        if (actor == null) {
            throw new IllegalStateException("Nenhum ator autenticado no contexto da requisição.");
        }
        return actor;
    }

    public static UUID organizationId() {
        Actor actor = CURRENT.get();
        return actor == null ? null : actor.organizationId();
    }

    public static UUID tenantIdentifier() {
        UUID organizationId = organizationId();
        return organizationId == null ? ROOT_TENANT : organizationId;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
