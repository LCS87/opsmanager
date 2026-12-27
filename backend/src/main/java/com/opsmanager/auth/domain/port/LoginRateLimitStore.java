package com.opsmanager.auth.domain.port;

import java.time.Duration;

/** Porta de contadores de falha de login por e-mail e por IP (Redis, com TTL). */
public interface LoginRateLimitStore {

    /** Incrementa o contador da chave e define o TTL na primeira falha; retorna o novo total. */
    long incrementFailure(String key, Duration window);

    long getFailures(String key);

    /** Tempo restante até a expiração da chave (zero quando não há TTL/ expirada). */
    Duration remainingTtl(String key);

    void reset(String key);
}
