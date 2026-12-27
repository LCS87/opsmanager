package com.opsmanager.auth.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.opsmanager.auth.domain.model.RefreshTokenData;
import com.opsmanager.shared.application.exception.ServiceUnavailableException;
import com.opsmanager.shared.domain.security.Role;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

/** Store de refresh tokens no Redis: chaves, revogação por família e indisponibilidade (503). */
@ExtendWith(MockitoExtension.class)
class RedisRefreshTokenStoreTest {

    private static final String HASH = "hash-1";
    private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID ORG_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID FAMILY_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final Duration TTL = Duration.ofDays(7);
    private static final RefreshTokenData DATA =
            new RefreshTokenData(
                    USER_ID, ORG_ID, Role.AGENT, FAMILY_ID, Instant.parse("2026-01-10T12:00:00Z"));

    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> valueOps;
    @Mock private SetOperations<String, String> setOps;

    private ObjectMapper objectMapper;
    private RedisRefreshTokenStore store;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        store = new RedisRefreshTokenStore(redis, objectMapper);
    }

    @Test
    void saveGravaTokenAtivoMarcadoresDeFamiliaEIndiceDoUsuario() {
        when(redis.opsForValue()).thenReturn(valueOps);
        when(redis.opsForSet()).thenReturn(setOps);

        store.save(HASH, DATA, TTL);

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(valueOps).set(eq("auth:refresh:" + HASH), json.capture(), eq(TTL));
        assertThat(json.getValue()).contains(USER_ID.toString()).contains("AGENT");
        verify(setOps).add("auth:family:" + FAMILY_ID, HASH);
        verify(redis).expire("auth:family:" + FAMILY_ID, TTL);
        verify(valueOps).set("auth:family-org:" + FAMILY_ID, ORG_ID.toString(), TTL);
        verify(setOps).add("auth:user-families:" + USER_ID, FAMILY_ID.toString());
        verify(redis).expire("auth:user-families:" + USER_ID, TTL);
    }

    @Test
    void findActiveEFindRotatedDesserializamOuRetornamVazio() throws Exception {
        String json = objectMapper.writeValueAsString(DATA);
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("auth:refresh:" + HASH)).thenReturn(json, (String) null);
        when(valueOps.get("auth:rotated:" + HASH)).thenReturn(json, (String) null);

        assertThat(store.findActive(HASH)).contains(DATA);
        assertThat(store.findActive(HASH)).isEmpty();
        assertThat(store.findRotated(HASH)).contains(DATA);
        assertThat(store.findRotated(HASH)).isEmpty();
    }

    @Test
    void markRotatedMoveTokenParaMarcadorERemoveDaFamilia() {
        when(redis.opsForValue()).thenReturn(valueOps);
        when(redis.opsForSet()).thenReturn(setOps);

        store.markRotated(HASH, DATA, TTL);

        verify(valueOps).set(eq("auth:rotated:" + HASH), anyString(), eq(TTL));
        verify(redis).delete("auth:refresh:" + HASH);
        verify(setOps).remove("auth:family:" + FAMILY_ID, HASH);
    }

    @Test
    void revokeFamilyApagaTokensDaFamiliaERemoveIndiceDoUsuario() {
        when(redis.opsForSet()).thenReturn(setOps);
        when(setOps.members("auth:family:" + FAMILY_ID)).thenReturn(Set.of("h1", "h2"));

        store.revokeFamily(USER_ID, FAMILY_ID);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> keys = ArgumentCaptor.forClass(List.class);
        verify(redis, atLeastOnce()).delete(keys.capture());
        assertThat(keys.getAllValues())
                .flatMap(list -> list)
                .contains(
                        "auth:refresh:h1",
                        "auth:rotated:h1",
                        "auth:refresh:h2",
                        "auth:rotated:h2",
                        "auth:family:" + FAMILY_ID,
                        "auth:family-org:" + FAMILY_ID);
        verify(setOps).remove("auth:user-families:" + USER_ID, FAMILY_ID.toString());
    }

    @Test
    void revokeFamilySemMembrosAtivosApagaApenasChavesDaFamilia() {
        when(redis.opsForSet()).thenReturn(setOps);
        when(setOps.members("auth:family:" + FAMILY_ID)).thenReturn(Set.of());

        store.revokeFamily(USER_ID, FAMILY_ID);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<String>> deleted = ArgumentCaptor.forClass(Collection.class);
        verify(redis, times(1)).delete(deleted.capture());
        assertThat(deleted.getValue())
                .containsExactly("auth:family:" + FAMILY_ID, "auth:family-org:" + FAMILY_ID);
        verify(setOps).remove("auth:user-families:" + USER_ID, FAMILY_ID.toString());
    }

    @Test
    void revokeAllForUserRevogaCadaFamiliaEApagaIndice() {
        when(redis.opsForSet()).thenReturn(setOps);
        when(setOps.members("auth:user-families:" + USER_ID))
                .thenReturn(Set.of(FAMILY_ID.toString()));
        when(setOps.members("auth:family:" + FAMILY_ID)).thenReturn(Set.of());

        store.revokeAllForUser(USER_ID);

        verify(redis).delete(List.of("auth:family:" + FAMILY_ID, "auth:family-org:" + FAMILY_ID));
        verify(redis).delete("auth:user-families:" + USER_ID);
    }

    @Test
    void revokeAllForUserSemFamiliasApenasApagaIndice() {
        when(redis.opsForSet()).thenReturn(setOps);
        when(setOps.members("auth:user-families:" + USER_ID)).thenReturn(null);

        store.revokeAllForUser(USER_ID);

        verify(redis).delete("auth:user-families:" + USER_ID);
    }

    @Test
    void revokeAllForUserAndOrganizationRevogaApenasFamiliasDaOrganizacao() {
        String userKey = "auth:user-families:" + USER_ID;
        UUID familyMatch = FAMILY_ID;
        UUID familyOther = UUID.fromString("44444444-4444-4444-4444-444444444444");
        UUID familyOrphan = UUID.fromString("55555555-5555-5555-5555-555555555555");
        UUID otherOrg = UUID.fromString("66666666-6666-6666-6666-666666666666");
        when(redis.opsForSet()).thenReturn(setOps);
        when(redis.opsForValue()).thenReturn(valueOps);
        when(setOps.members(userKey))
                .thenReturn(
                        Set.of(
                                familyMatch.toString(),
                                familyOther.toString(),
                                familyOrphan.toString()));
        when(valueOps.get("auth:family-org:" + familyMatch)).thenReturn(ORG_ID.toString());
        when(valueOps.get("auth:family-org:" + familyOther)).thenReturn(otherOrg.toString());
        when(valueOps.get("auth:family-org:" + familyOrphan)).thenReturn(null);
        when(setOps.members("auth:family:" + familyMatch)).thenReturn(Set.of());

        store.revokeAllForUserAndOrganization(USER_ID, ORG_ID);

        verify(redis)
                .delete(List.of("auth:family:" + familyMatch, "auth:family-org:" + familyMatch));
        verify(redis, never())
                .delete(List.of("auth:family:" + familyOther, "auth:family-org:" + familyOther));
        verify(setOps).remove(userKey, familyMatch.toString());
        verify(setOps, never()).remove(userKey, familyOther.toString());
        verify(setOps).remove(userKey, familyOrphan.toString());
    }

    @Test
    void falhaDoRedisVira503EmTodasAsOperacoes() {
        RedisConnectionFailureException down = new RedisConnectionFailureException("redis fora");
        when(redis.opsForValue()).thenReturn(valueOps);
        when(redis.opsForSet()).thenReturn(setOps);
        doThrow(down).when(valueOps).set(anyString(), anyString(), any(Duration.class));
        when(valueOps.get(anyString())).thenThrow(down);
        when(setOps.members(anyString())).thenThrow(down);

        assertUnavailable(() -> store.save(HASH, DATA, TTL), down);
        assertUnavailable(() -> store.findActive(HASH), down);
        assertUnavailable(() -> store.findRotated(HASH), down);
        assertUnavailable(() -> store.markRotated(HASH, DATA, TTL), down);
        assertUnavailable(() -> store.revokeFamily(USER_ID, FAMILY_ID), down);
        assertUnavailable(() -> store.revokeAllForUser(USER_ID), down);
        assertUnavailable(() -> store.revokeAllForUserAndOrganization(USER_ID, ORG_ID), down);
    }

    @Test
    void tokenArmazenadoComFormatoInvalidoFalhaComEstadoInconsistente() {
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("auth:refresh:" + HASH)).thenReturn("{invalido");

        assertThatThrownBy(() -> store.findActive(HASH))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Refresh token armazenado em formato inválido.");
    }

    private static void assertUnavailable(Runnable action, Throwable cause) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessage("Serviço de autenticação indisponível. Tente novamente em instantes.")
                .hasCause(cause);
    }
}
