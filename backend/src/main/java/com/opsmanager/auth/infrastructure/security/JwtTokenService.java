package com.opsmanager.auth.infrastructure.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import com.opsmanager.auth.application.port.out.AccessTokenIssuer;
import com.opsmanager.auth.application.port.out.IssuedAccessToken;
import com.opsmanager.auth.application.port.out.UserAccount;
import com.opsmanager.auth.infrastructure.config.JwtProperties;
import com.opsmanager.shared.domain.security.Role;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

/**
 * Emissão e validação de access tokens JWT HS256 (ADR-0004): iss/aud fixos, claims sub, org, role,
 * name e jti, com expiração curta (padrão 15 min).
 */
@Component
public class JwtTokenService implements AccessTokenIssuer {

    private final JwtProperties properties;
    private final Clock clock;
    private final NimbusJwtEncoder encoder;
    private final NimbusJwtDecoder decoder;

    public JwtTokenService(JwtProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        SecretKeySpec key =
                new SecretKeySpec(
                        properties.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JWKSource<SecurityContext> jwkSource = new ImmutableSecret<>(key);
        this.encoder = new NimbusJwtEncoder(jwkSource);
        this.decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> withIssuer =
                JwtValidators.createDefaultWithIssuer(properties.issuer());
        OAuth2TokenValidator<Jwt> withAudience =
                new JwtClaimValidator<List<String>>(
                        JwtClaimNames.AUD,
                        audience -> audience != null && audience.contains(properties.audience()));
        OAuth2TokenValidator<Jwt> requiredClaims =
                jwt -> {
                    if (jwt.getId() == null
                            || jwt.getSubject() == null
                            || jwt.getClaimAsString("org") == null
                            || jwt.getClaimAsString("role") == null
                            || jwt.getClaimAsString("name") == null) {
                        return OAuth2TokenValidatorResult.failure(
                                new OAuth2Error(
                                        "invalid_token",
                                        "Token sem as claims obrigatórias.",
                                        null));
                    }
                    return OAuth2TokenValidatorResult.success();
                };
        this.decoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<>(withIssuer, withAudience, requiredClaims));
    }

    @Override
    public IssuedAccessToken issue(UserAccount user, UUID organizationId, Role role) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.accessTokenTtl());
        JwtClaimsSet claims =
                JwtClaimsSet.builder()
                        .issuer(properties.issuer())
                        .audience(List.of(properties.audience()))
                        .subject(user.id().toString())
                        .id(UUID.randomUUID().toString())
                        .issuedAt(now)
                        .expiresAt(expiresAt)
                        .claim("org", organizationId.toString())
                        .claim("role", role.name())
                        .claim("name", user.name())
                        .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedAccessToken(token, properties.accessTokenTtl().toSeconds());
    }

    @Override
    public Duration refreshTokenTtl() {
        return properties.refreshTokenTtl();
    }

    /** Valida assinatura, iss, aud, exp e claims obrigatórias; retorna vazio se inválido. */
    public Optional<JwtClaims> parse(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Jwt jwt = decoder.decode(token);
            return Optional.of(
                    new JwtClaims(
                            UUID.fromString(jwt.getSubject()),
                            UUID.fromString(jwt.getClaimAsString("org")),
                            Role.valueOf(jwt.getClaimAsString("role")),
                            jwt.getClaimAsString("name"),
                            jwt.getId()));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
