package com.opsmanager.auth.infrastructure.persistence;

import com.opsmanager.auth.domain.port.LoginRateLimitStore;
import com.opsmanager.shared.application.exception.ServiceUnavailableException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** Contadores de falha de login no Redis (janela deslizante simples com TTL). */
@Component
public class RedisLoginRateLimitStore implements LoginRateLimitStore {

    private static final String UNAVAILABLE_MESSAGE =
            "Serviço de autenticação indisponível. Tente novamente em instantes.";

    private final StringRedisTemplate redis;

    public RedisLoginRateLimitStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public long incrementFailure(String key, Duration window) {
        try {
            Long count = redis.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redis.expire(key, window);
            }
            return count == null ? 0L : count;
        } catch (DataAccessException ex) {
            throw new ServiceUnavailableException(UNAVAILABLE_MESSAGE, ex);
        }
    }

    @Override
    public long getFailures(String key) {
        try {
            String value = redis.opsForValue().get(key);
            return value == null ? 0L : Long.parseLong(value);
        } catch (NumberFormatException ex) {
            return 0L;
        } catch (DataAccessException ex) {
            throw new ServiceUnavailableException(UNAVAILABLE_MESSAGE, ex);
        }
    }

    @Override
    public Duration remainingTtl(String key) {
        try {
            Long seconds = redis.getExpire(key, TimeUnit.SECONDS);
            return seconds == null || seconds <= 0 ? Duration.ZERO : Duration.ofSeconds(seconds);
        } catch (DataAccessException ex) {
            throw new ServiceUnavailableException(UNAVAILABLE_MESSAGE, ex);
        }
    }

    @Override
    public void reset(String key) {
        try {
            redis.delete(key);
        } catch (DataAccessException ex) {
            throw new ServiceUnavailableException(UNAVAILABLE_MESSAGE, ex);
        }
    }
}
