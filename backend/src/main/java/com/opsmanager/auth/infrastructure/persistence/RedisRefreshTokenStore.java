package com.opsmanager.auth.infrastructure.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opsmanager.auth.domain.model.RefreshTokenData;
import com.opsmanager.auth.domain.port.RefreshTokenStore;
import com.opsmanager.shared.application.exception.ServiceUnavailableException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Armazenamento de refresh tokens no Redis (ADR-0004).
 *
 * <p>Chaves: {@code auth:refresh:{sha256}} (token ativo), {@code auth:rotated:{sha256}} (marcador
 * de token já rotacionado para detectar reuso), {@code auth:family:{familyId}} (set de hashes
 * ativos da família), {@code auth:family-org:{familyId}} (organização da família) e {@code
 * auth:user-families:{userId}} (set de famílias do usuário). Falhas do Redis viram 503.
 */
@Component
public class RedisRefreshTokenStore implements RefreshTokenStore {

    private static final String ACTIVE_PREFIX = "auth:refresh:";
    private static final String ROTATED_PREFIX = "auth:rotated:";
    private static final String FAMILY_PREFIX = "auth:family:";
    private static final String FAMILY_ORG_PREFIX = "auth:family-org:";
    private static final String USER_FAMILIES_PREFIX = "auth:user-families:";
    private static final String UNAVAILABLE_MESSAGE =
            "Serviço de autenticação indisponível. Tente novamente em instantes.";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public RedisRefreshTokenStore(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    @Override
    public void save(String tokenHash, RefreshTokenData data, Duration ttl) {
        try {
            redis.opsForValue().set(activeKey(tokenHash), serialize(data), ttl);
            String familyKey = familyKey(data.familyId());
            redis.opsForSet().add(familyKey, tokenHash);
            redis.expire(familyKey, ttl);
            redis.opsForValue()
                    .set(familyOrgKey(data.familyId()), data.organizationId().toString(), ttl);
            String userFamiliesKey = userFamiliesKey(data.userId());
            redis.opsForSet().add(userFamiliesKey, data.familyId().toString());
            redis.expire(userFamiliesKey, ttl);
        } catch (DataAccessException ex) {
            throw unavailable(ex);
        }
    }

    @Override
    public Optional<RefreshTokenData> findActive(String tokenHash) {
        try {
            String json = redis.opsForValue().get(activeKey(tokenHash));
            return json == null ? Optional.empty() : Optional.of(deserialize(json));
        } catch (DataAccessException ex) {
            throw unavailable(ex);
        }
    }

    @Override
    public void markRotated(String tokenHash, RefreshTokenData data, Duration ttl) {
        try {
            redis.opsForValue().set(rotatedKey(tokenHash), serialize(data), ttl);
            redis.delete(activeKey(tokenHash));
            redis.opsForSet().remove(familyKey(data.familyId()), tokenHash);
        } catch (DataAccessException ex) {
            throw unavailable(ex);
        }
    }

    @Override
    public Optional<RefreshTokenData> findRotated(String tokenHash) {
        try {
            String json = redis.opsForValue().get(rotatedKey(tokenHash));
            return json == null ? Optional.empty() : Optional.of(deserialize(json));
        } catch (DataAccessException ex) {
            throw unavailable(ex);
        }
    }

    @Override
    public void revokeFamily(UUID userId, UUID familyId) {
        try {
            revokeFamilyInternal(familyId.toString());
            redis.opsForSet().remove(userFamiliesKey(userId), familyId.toString());
        } catch (DataAccessException ex) {
            throw unavailable(ex);
        }
    }

    @Override
    public void revokeAllForUser(UUID userId) {
        try {
            Set<String> familyIds = redis.opsForSet().members(userFamiliesKey(userId));
            if (familyIds != null) {
                for (String familyId : familyIds) {
                    revokeFamilyInternal(familyId);
                }
            }
            redis.delete(userFamiliesKey(userId));
        } catch (DataAccessException ex) {
            throw unavailable(ex);
        }
    }

    @Override
    public void revokeAllForUserAndOrganization(UUID userId, UUID organizationId) {
        try {
            String userFamiliesKey = userFamiliesKey(userId);
            Set<String> familyIds = redis.opsForSet().members(userFamiliesKey);
            if (familyIds != null) {
                for (String familyId : familyIds) {
                    String familyOrg = redis.opsForValue().get(familyOrgKey(familyId));
                    if (organizationId.toString().equals(familyOrg)) {
                        revokeFamilyInternal(familyId);
                        redis.opsForSet().remove(userFamiliesKey, familyId);
                    } else if (familyOrg == null) {
                        // Família sem metadados (ex.: expirada parcialmente): remove o índice.
                        redis.opsForSet().remove(userFamiliesKey, familyId);
                    }
                }
            }
        } catch (DataAccessException ex) {
            throw unavailable(ex);
        }
    }

    private void revokeFamilyInternal(String familyId) {
        String familyKey = familyKey(familyId);
        Set<String> members = redis.opsForSet().members(familyKey);
        if (members != null && !members.isEmpty()) {
            List<String> keys = new ArrayList<>(members.size() * 2);
            for (String member : members) {
                keys.add(activeKey(member));
                keys.add(rotatedKey(member));
            }
            redis.delete(keys);
        }
        redis.delete(List.of(familyKey, familyOrgKey(familyId)));
    }

    private String serialize(RefreshTokenData data) {
        try {
            return objectMapper.writeValueAsString(data);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Falha ao serializar refresh token.", ex);
        }
    }

    private RefreshTokenData deserialize(String json) {
        try {
            return objectMapper.readValue(json, RefreshTokenData.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Refresh token armazenado em formato inválido.", ex);
        }
    }

    private static ServiceUnavailableException unavailable(DataAccessException ex) {
        return new ServiceUnavailableException(UNAVAILABLE_MESSAGE, ex);
    }

    private static String activeKey(String tokenHash) {
        return ACTIVE_PREFIX + tokenHash;
    }

    private static String rotatedKey(String tokenHash) {
        return ROTATED_PREFIX + tokenHash;
    }

    private static String familyKey(Object familyId) {
        return FAMILY_PREFIX + familyId;
    }

    private static String familyOrgKey(Object familyId) {
        return FAMILY_ORG_PREFIX + familyId;
    }

    private static String userFamiliesKey(UUID userId) {
        return USER_FAMILIES_PREFIX + userId;
    }
}
