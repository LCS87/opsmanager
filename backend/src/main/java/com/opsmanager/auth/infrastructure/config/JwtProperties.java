package com.opsmanager.auth.infrastructure.config;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propriedades do JWT (app.security.jwt). O segredo HS256 precisa de ao menos 32 bytes; em produção
 * (perfil prod) deve ser informado via variável de ambiente JWT_SECRET.
 */
@ConfigurationProperties(prefix = "app.security.jwt")
public record JwtProperties(
        String issuer,
        String audience,
        String secret,
        Duration accessTokenTtl,
        Duration refreshTokenTtl) {

    public JwtProperties {
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("app.security.jwt.issuer é obrigatório.");
        }
        if (audience == null || audience.isBlank()) {
            throw new IllegalArgumentException("app.security.jwt.audience é obrigatório.");
        }
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException(
                    "app.security.jwt.secret deve ter ao menos 32 bytes (HS256).");
        }
        if (accessTokenTtl == null || accessTokenTtl.isZero() || accessTokenTtl.isNegative()) {
            throw new IllegalArgumentException(
                    "app.security.jwt.access-token-ttl deve ser uma duração positiva.");
        }
        if (refreshTokenTtl == null || refreshTokenTtl.isZero() || refreshTokenTtl.isNegative()) {
            throw new IllegalArgumentException(
                    "app.security.jwt.refresh-token-ttl deve ser uma duração positiva.");
        }
    }
}
