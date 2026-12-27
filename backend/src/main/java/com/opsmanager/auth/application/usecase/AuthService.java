package com.opsmanager.auth.application.usecase;

import com.opsmanager.auth.application.command.LoginCommand;
import com.opsmanager.auth.application.command.RegisterOrganizationCommand;
import com.opsmanager.auth.application.port.in.AuthQueryUseCase;
import com.opsmanager.auth.application.port.in.LoginUseCase;
import com.opsmanager.auth.application.port.in.LogoutUseCase;
import com.opsmanager.auth.application.port.in.RefreshTokenUseCase;
import com.opsmanager.auth.application.port.in.RegisterOrganizationUseCase;
import com.opsmanager.auth.application.port.in.SwitchOrganizationUseCase;
import com.opsmanager.auth.application.port.out.AccessTokenIssuer;
import com.opsmanager.auth.application.port.out.IssuedAccessToken;
import com.opsmanager.auth.application.port.out.MembershipDirectoryPort;
import com.opsmanager.auth.application.port.out.MembershipSnapshot;
import com.opsmanager.auth.application.port.out.OrganizationRegistrationPort;
import com.opsmanager.auth.application.port.out.RegisteredOrganization;
import com.opsmanager.auth.application.port.out.UserAccount;
import com.opsmanager.auth.application.port.out.UserAccountPort;
import com.opsmanager.auth.application.query.AuthResult;
import com.opsmanager.auth.application.query.MeResult;
import com.opsmanager.auth.application.query.OrganizationSummary;
import com.opsmanager.auth.application.query.RefreshResult;
import com.opsmanager.auth.application.query.UserSummary;
import com.opsmanager.auth.domain.model.RefreshTokenData;
import com.opsmanager.auth.domain.port.LoginRateLimitStore;
import com.opsmanager.auth.domain.port.RefreshTokenStore;
import com.opsmanager.shared.application.exception.AccountLockedException;
import com.opsmanager.shared.application.exception.BusinessRuleException;
import com.opsmanager.shared.application.exception.ConflictException;
import com.opsmanager.shared.application.exception.InvalidCredentialsException;
import com.opsmanager.shared.application.exception.TooManyRequestsException;
import com.opsmanager.shared.application.exception.UnauthenticatedException;
import com.opsmanager.shared.application.port.AuditActions;
import com.opsmanager.shared.application.port.AuditEvent;
import com.opsmanager.shared.application.port.AuditPublisher;
import com.opsmanager.shared.application.port.PasswordHasher;
import com.opsmanager.shared.application.security.Actor;
import com.opsmanager.shared.application.security.PasswordPolicy;
import com.opsmanager.shared.application.security.SecureTokens;
import com.opsmanager.shared.domain.Uuids;
import com.opsmanager.shared.domain.security.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Casos de uso de autenticação: registro de organização, login com rate limit, refresh rotativo com
 * detecção de reuso, logout, troca de organização e /auth/me.
 */
@Service
public class AuthService
        implements RegisterOrganizationUseCase,
                LoginUseCase,
                RefreshTokenUseCase,
                LogoutUseCase,
                SwitchOrganizationUseCase,
                AuthQueryUseCase {

    static final int MAX_EMAIL_FAILURES = 5;
    static final int MAX_IP_FAILURES = 20;
    static final Duration LOGIN_FAILURE_WINDOW = Duration.ofMinutes(15);
    private static final String EMAIL_KEY_PREFIX = "auth:login-fail:email:";
    private static final String IP_KEY_PREFIX = "auth:login-fail:ip:";
    private static final String INVALID_CREDENTIALS_MESSAGE = "E-mail ou senha incorretos.";
    private static final String INVALID_REFRESH_MESSAGE = "Refresh token inválido ou expirado.";
    private static final int MAX_NAME_LENGTH = 120;

    private final UserAccountPort userAccountPort;
    private final OrganizationRegistrationPort organizationRegistrationPort;
    private final MembershipDirectoryPort membershipDirectoryPort;
    private final PasswordHasher passwordHasher;
    private final AccessTokenIssuer accessTokenIssuer;
    private final RefreshTokenStore refreshTokenStore;
    private final LoginRateLimitStore rateLimitStore;
    private final AuditPublisher auditPublisher;
    private final Clock clock;

    public AuthService(
            UserAccountPort userAccountPort,
            OrganizationRegistrationPort organizationRegistrationPort,
            MembershipDirectoryPort membershipDirectoryPort,
            PasswordHasher passwordHasher,
            AccessTokenIssuer accessTokenIssuer,
            RefreshTokenStore refreshTokenStore,
            LoginRateLimitStore rateLimitStore,
            AuditPublisher auditPublisher,
            Clock clock) {
        this.userAccountPort = userAccountPort;
        this.organizationRegistrationPort = organizationRegistrationPort;
        this.membershipDirectoryPort = membershipDirectoryPort;
        this.passwordHasher = passwordHasher;
        this.accessTokenIssuer = accessTokenIssuer;
        this.refreshTokenStore = refreshTokenStore;
        this.rateLimitStore = rateLimitStore;
        this.auditPublisher = auditPublisher;
        this.clock = clock;
    }

    @Override
    @Transactional
    public AuthResult register(RegisterOrganizationCommand command) {
        String adminName = validatePersonName(command.adminName());
        String email = normalizeEmail(command.adminEmail());
        PasswordPolicy.validate(command.password());
        if (userAccountPort.existsByEmail(email)) {
            throw new ConflictException("E-mail já cadastrado.");
        }
        String passwordHash = passwordHasher.hash(command.password());
        UserAccount user = userAccountPort.createUser(adminName, email, passwordHash);
        RegisteredOrganization organization =
                organizationRegistrationPort.register(
                        command.organizationName(), command.document(), user.id(), user.email());
        MembershipSnapshot membership =
                new MembershipSnapshot(
                        organization.id(),
                        organization.name(),
                        organization.slug(),
                        Role.ORG_ADMIN,
                        null);
        auditPublisher.publish(
                AuditEvent.of(
                                organization.id(),
                                user.id(),
                                user.email(),
                                AuditActions.USER_REGISTERED,
                                "User",
                                user.id().toString(),
                                "Usuário registrado como administrador da organização "
                                        + organization.name()
                                        + ".")
                        .withStates(null, Map.of("name", user.name(), "email", user.email())));
        IssuedSession session = issueSession(user, membership);
        return toAuthResult(user, membership, List.of(membership), session);
    }

    @Override
    @Transactional
    public AuthResult login(LoginCommand command, String clientIp) {
        String email = normalizeEmail(command.email());
        String ip = clientIp == null || clientIp.isBlank() ? "unknown" : clientIp;
        String emailKey = EMAIL_KEY_PREFIX + email;
        String ipKey = IP_KEY_PREFIX + ip;
        checkLoginBlocks(emailKey, ipKey);

        UserAccount user = userAccountPort.findByEmail(email).orElse(null);
        boolean passwordMatches =
                user != null && passwordHasher.matches(command.password(), user.passwordHash());
        if (user == null || !user.isActive() || !passwordMatches) {
            registerLoginFailure(emailKey, ipKey, ip, email, user == null ? null : user.id());
            throw new InvalidCredentialsException(INVALID_CREDENTIALS_MESSAGE);
        }
        List<MembershipSnapshot> memberships =
                membershipDirectoryPort.findActiveByUserId(user.id());
        if (memberships.isEmpty()) {
            throw new InvalidCredentialsException(INVALID_CREDENTIALS_MESSAGE);
        }
        rateLimitStore.reset(emailKey);
        userAccountPort.recordLogin(user.id(), clock.instant());
        MembershipSnapshot active = memberships.get(0);
        IssuedSession session = issueSession(user, active);
        auditPublisher.publish(
                AuditEvent.of(
                        active.organizationId(),
                        user.id(),
                        user.email(),
                        AuditActions.USER_LOGGED_IN,
                        "User",
                        user.id().toString(),
                        "Login realizado com sucesso."));
        return toAuthResult(user, active, memberships, session);
    }

    @Override
    @Transactional
    public RefreshResult refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new UnauthenticatedException(INVALID_REFRESH_MESSAGE);
        }
        String tokenHash = SecureTokens.sha256Hex(refreshToken.trim());
        Optional<RefreshTokenData> active = refreshTokenStore.findActive(tokenHash);
        if (active.isEmpty()) {
            Optional<RefreshTokenData> rotated = refreshTokenStore.findRotated(tokenHash);
            if (rotated.isPresent()) {
                RefreshTokenData reused = rotated.get();
                refreshTokenStore.revokeFamily(reused.userId(), reused.familyId());
                auditPublisher.publishIndependently(
                        AuditEvent.of(
                                reused.organizationId(),
                                reused.userId(),
                                null,
                                AuditActions.REFRESH_TOKEN_REUSE_DETECTED,
                                "Session",
                                reused.familyId().toString(),
                                "Reuso de refresh token detectado; família de tokens revogada."));
            }
            throw new UnauthenticatedException(INVALID_REFRESH_MESSAGE);
        }
        RefreshTokenData data = active.get();
        Optional<UserAccount> userOpt =
                userAccountPort.findById(data.userId()).filter(UserAccount::isActive);
        Optional<MembershipSnapshot> membershipOpt =
                membershipDirectoryPort
                        .findActive(data.userId(), data.organizationId())
                        .filter(membership -> membership.role() == data.role());
        if (userOpt.isEmpty() || membershipOpt.isEmpty()) {
            refreshTokenStore.revokeFamily(data.userId(), data.familyId());
            auditPublisher.publishIndependently(
                    AuditEvent.of(
                            data.organizationId(),
                            data.userId(),
                            userOpt.map(UserAccount::email).orElse(null),
                            AuditActions.USER_LOGGED_OUT,
                            "Session",
                            data.familyId().toString(),
                            "Sessão revogada por usuário ou membership inativo."));
            throw new UnauthenticatedException("Sessão inválida. Faça login novamente.");
        }
        UserAccount user = userOpt.get();
        MembershipSnapshot membership = membershipOpt.get();
        Instant now = clock.instant();
        Duration ttl = accessTokenIssuer.refreshTokenTtl();
        Duration remaining = ttl.minus(Duration.between(data.issuedAt(), now));
        if (remaining.isZero() || remaining.isNegative()) {
            remaining = Duration.ofSeconds(1);
        }
        refreshTokenStore.markRotated(tokenHash, data, remaining);
        String newRefreshToken = SecureTokens.generate();
        RefreshTokenData newData =
                new RefreshTokenData(
                        user.id(),
                        membership.organizationId(),
                        membership.role(),
                        data.familyId(),
                        now);
        refreshTokenStore.save(SecureTokens.sha256Hex(newRefreshToken), newData, ttl);
        IssuedAccessToken access =
                accessTokenIssuer.issue(user, membership.organizationId(), membership.role());
        auditPublisher.publish(
                AuditEvent.of(
                        membership.organizationId(),
                        user.id(),
                        user.email(),
                        AuditActions.TOKEN_REFRESHED,
                        "Session",
                        data.familyId().toString(),
                        "Token de acesso renovado."));
        return new RefreshResult(access.token(), newRefreshToken, access.expiresInSeconds());
    }

    @Override
    @Transactional
    public void logout(Actor actor, String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new BusinessRuleException("Informe o refresh token a ser revogado.");
        }
        String tokenHash = SecureTokens.sha256Hex(refreshToken.trim());
        Optional<RefreshTokenData> data =
                refreshTokenStore
                        .findActive(tokenHash)
                        .or(() -> refreshTokenStore.findRotated(tokenHash));
        if (data.isPresent() && data.get().userId().equals(actor.userId())) {
            RefreshTokenData session = data.get();
            refreshTokenStore.revokeFamily(session.userId(), session.familyId());
            auditPublisher.publish(
                    AuditEvent.of(
                            actor.organizationId(),
                            actor.userId(),
                            actor.email(),
                            AuditActions.USER_LOGGED_OUT,
                            "Session",
                            session.familyId().toString(),
                            "Logout realizado; família de refresh tokens revogada."));
        }
    }

    @Override
    @Transactional
    public AuthResult switchOrganization(Actor actor, UUID organizationId) {
        if (organizationId == null) {
            throw new BusinessRuleException("organizationId é obrigatório.");
        }
        UserAccount user =
                userAccountPort
                        .findById(actor.userId())
                        .filter(UserAccount::isActive)
                        .orElseThrow(() ->
                                new UnauthenticatedException(
                                        "Usuário autenticado não encontrado."));
        List<MembershipSnapshot> memberships =
                membershipDirectoryPort.findActiveByUserId(user.id());
        MembershipSnapshot target =
                memberships.stream()
                        .filter(membership -> membership.organizationId().equals(organizationId))
                        .findFirst()
                        .orElseThrow(() ->
                                new AccessDeniedException(
                                        "Você não tem acesso a esta organização."));
        refreshTokenStore.revokeAllForUserAndOrganization(user.id(), actor.organizationId());
        IssuedSession session = issueSession(user, target);
        auditPublisher.publish(
                AuditEvent.of(
                                target.organizationId(),
                                user.id(),
                                user.email(),
                                AuditActions.ORGANIZATION_SWITCHED,
                                "Organization",
                                target.organizationId().toString(),
                                "Organização ativa alterada.")
                        .withStates(
                                Map.of("organizationId", actor.organizationId().toString()),
                                Map.of("organizationId", target.organizationId().toString())));
        return toAuthResult(user, target, memberships, session);
    }

    @Override
    @Transactional(readOnly = true)
    public MeResult me(Actor actor) {
        UserAccount user =
                userAccountPort
                        .findById(actor.userId())
                        .filter(UserAccount::isActive)
                        .orElseThrow(() ->
                                new UnauthenticatedException(
                                        "Usuário autenticado não encontrado."));
        List<MembershipSnapshot> memberships =
                membershipDirectoryPort.findActiveByUserId(user.id());
        MembershipSnapshot active =
                memberships.stream()
                        .filter(membership ->
                                membership.organizationId().equals(actor.organizationId()))
                        .findFirst()
                        .orElseThrow(() ->
                                new UnauthenticatedException(
                                        "Sessão inválida. Faça login novamente."));
        return new MeResult(
                toUserSummary(user),
                toOrganizationSummary(active),
                memberships.stream().map(AuthService::toOrganizationSummary).toList());
    }

    private void checkLoginBlocks(String emailKey, String ipKey) {
        checkBlock(
                emailKey,
                MAX_EMAIL_FAILURES,
                "Conta temporariamente bloqueada por excesso de tentativas de login. Tente"
                        + " novamente em %d minuto(s).",
                true);
        checkBlock(
                ipKey,
                MAX_IP_FAILURES,
                "Muitas tentativas de login a partir deste IP. Tente novamente em %d minuto(s).",
                false);
    }

    private void checkBlock(String key, long limit, String messageTemplate, boolean account) {
        if (rateLimitStore.getFailures(key) < limit) {
            return;
        }
        Duration remaining = rateLimitStore.remainingTtl(key);
        if (remaining.isZero() || remaining.isNegative()) {
            rateLimitStore.reset(key);
            return;
        }
        String message = String.format(Locale.ROOT, messageTemplate, minutesCeil(remaining));
        if (account) {
            throw new AccountLockedException(message);
        }
        throw new TooManyRequestsException(message);
    }

    private void registerLoginFailure(
            String emailKey, String ipKey, String ip, String email, UUID userId) {
        long emailFailures = rateLimitStore.incrementFailure(emailKey, LOGIN_FAILURE_WINDOW);
        long ipFailures = rateLimitStore.incrementFailure(ipKey, LOGIN_FAILURE_WINDOW);
        String entityId = userId == null ? null : userId.toString();
        auditPublisher.publishIndependently(
                AuditEvent.of(
                        null,
                        userId,
                        email,
                        AuditActions.LOGIN_FAILED,
                        "User",
                        entityId,
                        "Falha de login."));
        if (emailFailures == MAX_EMAIL_FAILURES) {
            auditPublisher.publishIndependently(
                    AuditEvent.of(
                            null,
                            userId,
                            email,
                            AuditActions.ACCOUNT_LOCKED,
                            "User",
                            entityId,
                            "Conta bloqueada temporariamente por excesso de tentativas de login."));
        }
        if (ipFailures == MAX_IP_FAILURES) {
            auditPublisher.publishIndependently(
                    AuditEvent.of(
                            null,
                            null,
                            email,
                            AuditActions.ACCOUNT_LOCKED,
                            "ClientIp",
                            ip,
                            "Limite de tentativas de login por IP atingido."));
        }
    }

    private IssuedSession issueSession(UserAccount user, MembershipSnapshot membership) {
        Instant now = clock.instant();
        UUID familyId = Uuids.timeOrdered();
        String refreshToken = SecureTokens.generate();
        RefreshTokenData data =
                new RefreshTokenData(
                        user.id(), membership.organizationId(), membership.role(), familyId, now);
        refreshTokenStore.save(
                SecureTokens.sha256Hex(refreshToken), data, accessTokenIssuer.refreshTokenTtl());
        IssuedAccessToken access =
                accessTokenIssuer.issue(user, membership.organizationId(), membership.role());
        return new IssuedSession(access.token(), refreshToken, access.expiresInSeconds());
    }

    private static AuthResult toAuthResult(
            UserAccount user,
            MembershipSnapshot active,
            List<MembershipSnapshot> memberships,
            IssuedSession session) {
        return new AuthResult(
                toUserSummary(user),
                toOrganizationSummary(active),
                memberships.stream().map(AuthService::toOrganizationSummary).toList(),
                session.accessToken(),
                session.refreshToken(),
                session.expiresIn());
    }

    private static UserSummary toUserSummary(UserAccount user) {
        return new UserSummary(user.id(), user.name(), user.email());
    }

    private static OrganizationSummary toOrganizationSummary(MembershipSnapshot membership) {
        return new OrganizationSummary(
                membership.organizationId(),
                membership.organizationName(),
                membership.organizationSlug(),
                membership.role().name());
    }

    private static String validatePersonName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessRuleException("Nome é obrigatório.");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new BusinessRuleException(
                    "Nome deve ter no máximo " + MAX_NAME_LENGTH + " caracteres.");
        }
        return trimmed;
    }

    private static String normalizeEmail(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessRuleException("E-mail é obrigatório.");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if (!normalized.contains("@")
                || normalized.startsWith("@")
                || normalized.endsWith("@")
                || normalized.length() > 160) {
            throw new BusinessRuleException("E-mail inválido.");
        }
        return normalized;
    }

    private static long minutesCeil(Duration duration) {
        long seconds = Math.max(1, duration.toSeconds());
        return Math.max(1, (seconds + 59) / 60);
    }

    private record IssuedSession(String accessToken, String refreshToken, long expiresIn) {}
}
