package com.opsmanager.shared.application.port;

/** Porta de publicação de eventos de auditoria (implementada pelo módulo {@code audit}). */
public interface AuditPublisher {

    /**
     * Publica o evento na transação corrente: a persistência acontece no {@code BEFORE_COMMIT}. Se
     * a transação sofrer rollback, o registro de auditoria também é descartado.
     */
    void publish(AuditEvent event);

    /**
     * Publica o evento em uma transação própria ({@code REQUIRES_NEW}), garantindo o registro mesmo
     * quando o caso de uso lança exceção em seguida (ex.: falha de login, reuso de refresh token).
     */
    void publishIndependently(AuditEvent event);
}
