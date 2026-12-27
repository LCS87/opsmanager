package com.opsmanager.auth.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.opsmanager.shared.application.exception.ServiceUnavailableException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

/** Contadores de rate limit no Redis: operações normais e indisponibilidade (503). */
@ExtendWith(MockitoExtension.class)
class RedisLoginRateLimitStoreTest {

    private static final String KEY = "auth:login-fail:email:ana@example.com";
    private static final Duration WINDOW = Duration.ofMinutes(15);

    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> valueOps;

    private RedisLoginRateLimitStore store;

    @BeforeEach
    void setUp() {
        store = new RedisLoginRateLimitStore(redis);
    }

    @Test
    void incrementFailureDefineTtlApenasNaPrimeiraFalha() {
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.increment(KEY)).thenReturn(1L, 5L);

        assertThat(store.incrementFailure(KEY, WINDOW)).isEqualTo(1L);
        verify(redis).expire(KEY, WINDOW);

        assertThat(store.incrementFailure(KEY, WINDOW)).isEqualTo(5L);
        verify(redis, never()).expire(KEY, Duration.ofMinutes(1));
    }

    @Test
    void incrementFailureTrataContadorNuloComoZero() {
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.increment(KEY)).thenReturn(null);

        assertThat(store.incrementFailure(KEY, WINDOW)).isZero();
        verify(redis, never()).expire(KEY, WINDOW);
    }

    @Test
    void getFailuresLeNumeroETrataAusenteOuInvalido() {
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.get(KEY)).thenReturn("3", null, "nao-numero");

        assertThat(store.getFailures(KEY)).isEqualTo(3L);
        assertThat(store.getFailures(KEY)).isZero();
        assertThat(store.getFailures(KEY)).isZero();
    }

    @Test
    void remainingTtlConverteSegundosETrataAusenteNaoPositivo() {
        when(redis.getExpire(KEY, TimeUnit.SECONDS)).thenReturn(120L, null, -2L, 0L);

        assertThat(store.remainingTtl(KEY)).isEqualTo(Duration.ofSeconds(120));
        assertThat(store.remainingTtl(KEY)).isEqualTo(Duration.ZERO);
        assertThat(store.remainingTtl(KEY)).isEqualTo(Duration.ZERO);
        assertThat(store.remainingTtl(KEY)).isEqualTo(Duration.ZERO);
    }

    @Test
    void resetRemoveChave() {
        store.reset(KEY);

        verify(redis).delete(KEY);
    }

    @Test
    void falhaDoRedisVira503EmTodasAsOperacoes() {
        RedisConnectionFailureException down = new RedisConnectionFailureException("redis fora");
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.increment(KEY)).thenThrow(down);
        when(valueOps.get(KEY)).thenThrow(down);
        when(redis.getExpire(KEY, TimeUnit.SECONDS)).thenThrow(down);
        when(redis.delete(KEY)).thenThrow(down);

        assertUnavailable(() -> store.incrementFailure(KEY, WINDOW), down);
        assertUnavailable(() -> store.getFailures(KEY), down);
        assertUnavailable(() -> store.remainingTtl(KEY), down);
        assertUnavailable(() -> store.reset(KEY), down);
    }

    private static void assertUnavailable(Runnable action, Throwable cause) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessage("Serviço de autenticação indisponível. Tente novamente em instantes.")
                .hasCause(cause);
    }
}
