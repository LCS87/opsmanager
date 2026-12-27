package com.opsmanager.auth.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.opsmanager.auth.application.port.out.IssuedAccessToken;
import com.opsmanager.auth.application.port.out.UserAccount;
import com.opsmanager.auth.infrastructure.config.JwtProperties;
import com.opsmanager.shared.domain.security.Role;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Emissão e validação de access tokens JWT HS256 (ADR-0004). */
class JwtTokenServiceTest {

    private static final String SECRET = "opsmanager-test-secret-com-pelo-menos-32-bytes";
    private static final String OTHER_SECRET = "outro-segredo-de-teste-com-32-bytes-ou-mais!!";
    private static final Instant FIXED = Instant.now();
    private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID ORG_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UserAccount USER =
            new UserAccount(USER_ID, "Ana Souza", "ana@example.com", "hash", true);

    private static JwtProperties properties(String secret) {
        return new JwtProperties(
                "opsmanager-api",
                "opsmanager-web",
                secret,
                Duration.ofMinutes(15),
                Duration.ofDays(7));
    }

    private static JwtTokenService service(String secret, Instant instant) {
        return new JwtTokenService(properties(secret), Clock.fixed(instant, ZoneOffset.UTC));
    }

    @Test
    void issueEParseFazemRoundTripDasClaims() {
        JwtTokenService service = service(SECRET, FIXED);

        IssuedAccessToken issued = service.issue(USER, ORG_ID, Role.MANAGER);

        assertThat(issued.token()).isNotBlank();
        assertThat(issued.expiresInSeconds()).isEqualTo(900);
        assertThat(service.refreshTokenTtl()).isEqualTo(Duration.ofDays(7));

        String headerJson =
                new String(
                        Base64.getUrlDecoder().decode(issued.token().split("\\.")[0]),
                        StandardCharsets.UTF_8);
        assertThat(headerJson).contains("HS256");

        Optional<JwtClaims> parsed = service.parse(issued.token());
        assertThat(parsed).isPresent();
        JwtClaims claims = parsed.orElseThrow();
        assertThat(claims.userId()).isEqualTo(USER_ID);
        assertThat(claims.organizationId()).isEqualTo(ORG_ID);
        assertThat(claims.role()).isEqualTo(Role.MANAGER);
        assertThat(claims.name()).isEqualTo("Ana Souza");
        assertThat(claims.jti()).isNotBlank();
        // Cada emissão gera um jti novo.
        String otherJti =
                service.parse(service.issue(USER, ORG_ID, Role.MANAGER).token())
                        .orElseThrow()
                        .jti();
        assertThat(otherJti).isNotEqualTo(claims.jti());
    }

    @Test
    void parseRejeitaTokenNuloEmBrancoMalformadoOuAdulterado() {
        JwtTokenService service = service(SECRET, FIXED);
        String token = service.issue(USER, ORG_ID, Role.AGENT).token();
        String[] parts = token.split("\\.");
        // Altera o último caractere da assinatura.
        char last = parts[2].charAt(parts[2].length() - 1);
        String tampered =
                parts[0]
                        + "."
                        + parts[1]
                        + "."
                        + parts[2].substring(0, parts[2].length() - 1)
                        + (last == 'A' ? 'B' : 'A');

        assertThat(service.parse(null)).isEmpty();
        assertThat(service.parse("   ")).isEmpty();
        assertThat(service.parse("nao-e-um-jwt")).isEmpty();
        assertThat(service.parse(tampered)).isEmpty();
    }

    @Test
    void parseRejeitaTokenAssinadoComOutroSegredo() {
        String foreignToken =
                service(OTHER_SECRET, FIXED).issue(USER, ORG_ID, Role.ORG_ADMIN).token();

        assertThat(service(SECRET, FIXED).parse(foreignToken)).isEmpty();
    }

    @Test
    void parseRejeitaTokenExpirado() {
        // Emitido no passado: já expirou em relação ao relógio real usado pelo decoder.
        Instant past = Instant.now().minus(Duration.ofHours(1));
        String expired = service(SECRET, past).issue(USER, ORG_ID, Role.AGENT).token();

        assertThat(service(SECRET, past).parse(expired)).isEmpty();
    }

    @Test
    void parseRejeitaTokenSemClaimsObrigatoriasOuComSubjectInvalido() throws Exception {
        JwtTokenService service = service(SECRET, FIXED);
        Instant now = Instant.now();
        MACSigner signer = new MACSigner(SECRET.getBytes(StandardCharsets.UTF_8));

        // Sem a claim "role".
        SignedJWT withoutRole =
                new SignedJWT(
                        new JWSHeader(JWSAlgorithm.HS256),
                        new JWTClaimsSet.Builder()
                                .issuer("opsmanager-api")
                                .audience(List.of("opsmanager-web"))
                                .subject(USER_ID.toString())
                                .jwtID(UUID.randomUUID().toString())
                                .issueTime(Date.from(now))
                                .expirationTime(Date.from(now.plusSeconds(900)))
                                .claim("org", ORG_ID.toString())
                                .claim("name", "Ana Souza")
                                .build());
        withoutRole.sign(signer);
        assertThat(service.parse(withoutRole.serialize())).isEmpty();

        // Subject que não é UUID.
        SignedJWT invalidSubject =
                new SignedJWT(
                        new JWSHeader(JWSAlgorithm.HS256),
                        new JWTClaimsSet.Builder()
                                .issuer("opsmanager-api")
                                .audience(List.of("opsmanager-web"))
                                .subject("nao-e-uuid")
                                .jwtID(UUID.randomUUID().toString())
                                .issueTime(Date.from(now))
                                .expirationTime(Date.from(now.plusSeconds(900)))
                                .claim("org", ORG_ID.toString())
                                .claim("role", "AGENT")
                                .claim("name", "Ana Souza")
                                .build());
        invalidSubject.sign(signer);
        assertThat(service.parse(invalidSubject.serialize())).isEmpty();
    }

    @Test
    void parseRejeitaAudienciaDiferente() throws Exception {
        Instant now = Instant.now();
        SignedJWT otherAudience =
                new SignedJWT(
                        new JWSHeader(JWSAlgorithm.HS256),
                        new JWTClaimsSet.Builder()
                                .issuer("opsmanager-api")
                                .audience(List.of("outra-audiencia"))
                                .subject(USER_ID.toString())
                                .jwtID(UUID.randomUUID().toString())
                                .issueTime(Date.from(now))
                                .expirationTime(Date.from(now.plusSeconds(900)))
                                .claim("org", ORG_ID.toString())
                                .claim("role", "AGENT")
                                .claim("name", "Ana Souza")
                                .build());
        otherAudience.sign(new MACSigner(SECRET.getBytes(StandardCharsets.UTF_8)));

        assertThat(service(SECRET, FIXED).parse(otherAudience.serialize())).isEmpty();
    }

    @Test
    void jwtPropertiesValidaSegredoIssuerAudienceETtls() {
        assertThatThrownBy(() ->
                        new JwtProperties(
                                " ", "web", SECRET, Duration.ofMinutes(15), Duration.ofDays(7)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("issuer");
        assertThatThrownBy(() ->
                        new JwtProperties(
                                "api", null, SECRET, Duration.ofMinutes(15), Duration.ofDays(7)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("audience");
        assertThatThrownBy(() ->
                        new JwtProperties(
                                "api", "web", "curto", Duration.ofMinutes(15), Duration.ofDays(7)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("32 bytes");
        assertThatThrownBy(() ->
                        new JwtProperties(
                                "api", "web", null, Duration.ofMinutes(15), Duration.ofDays(7)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("32 bytes");
        assertThatThrownBy(() ->
                        new JwtProperties("api", "web", SECRET, Duration.ZERO, Duration.ofDays(7)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("access-token-ttl");
        assertThatThrownBy(() ->
                        new JwtProperties(
                                "api",
                                "web",
                                SECRET,
                                Duration.ofMinutes(15),
                                Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("refresh-token-ttl");
        assertThatThrownBy(() -> new JwtProperties("api", "web", SECRET, null, Duration.ofDays(7)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                        () -> new JwtProperties("api", "web", SECRET, Duration.ofMinutes(15), null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
