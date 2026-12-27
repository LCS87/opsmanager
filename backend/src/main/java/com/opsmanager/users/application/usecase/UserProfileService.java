package com.opsmanager.users.application.usecase;

import com.opsmanager.shared.application.exception.BusinessRuleException;
import com.opsmanager.shared.application.exception.UnauthenticatedException;
import com.opsmanager.shared.application.port.AuditActions;
import com.opsmanager.shared.application.port.AuditEvent;
import com.opsmanager.shared.application.port.AuditPublisher;
import com.opsmanager.shared.application.port.PasswordHasher;
import com.opsmanager.shared.application.port.SessionRevoker;
import com.opsmanager.shared.application.security.Actor;
import com.opsmanager.shared.application.security.PasswordPolicy;
import com.opsmanager.users.application.command.ChangePasswordCommand;
import com.opsmanager.users.application.command.UpdateProfileCommand;
import com.opsmanager.users.application.port.in.UserProfileUseCase;
import com.opsmanager.users.application.query.UserProfileView;
import com.opsmanager.users.domain.model.User;
import com.opsmanager.users.domain.port.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implementação dos casos de uso de perfil, troca de senha e preferências do usuário. */
@Service
public class UserProfileService implements UserProfileUseCase {

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final SessionRevoker sessionRevoker;
    private final AuditPublisher auditPublisher;
    private final Clock clock;

    public UserProfileService(
            UserRepository userRepository,
            PasswordHasher passwordHasher,
            SessionRevoker sessionRevoker,
            AuditPublisher auditPublisher,
            Clock clock) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.sessionRevoker = sessionRevoker;
        this.auditPublisher = auditPublisher;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public UserProfileView getProfile(Actor actor) {
        return toView(loadActor(actor));
    }

    @Override
    @Transactional
    public UserProfileView updateProfile(Actor actor, UpdateProfileCommand command) {
        String newName = validateName(command.name());
        User user = loadActor(actor);
        String previousName = user.name();
        user.updateName(newName, clock.instant());
        User saved = userRepository.save(user);

        auditPublisher.publish(
                AuditEvent.of(
                                actor.organizationId(),
                                actor.userId(),
                                actor.email(),
                                AuditActions.USER_PROFILE_UPDATED,
                                "User",
                                user.id().toString(),
                                "Perfil atualizado pelo próprio usuário.")
                        .withStates(Map.of("name", previousName), Map.of("name", saved.name())));
        return toView(saved);
    }

    @Override
    @Transactional
    public void changePassword(Actor actor, ChangePasswordCommand command) {
        User user = loadActor(actor);
        if (!passwordHasher.matches(command.currentPassword(), user.passwordHash())) {
            throw new BusinessRuleException("Senha atual incorreta.");
        }
        PasswordPolicy.validate(command.newPassword());
        if (passwordHasher.matches(command.newPassword(), user.passwordHash())) {
            throw new BusinessRuleException("A nova senha deve ser diferente da senha atual.");
        }
        Instant now = clock.instant();
        user.changePassword(passwordHasher.hash(command.newPassword()), now);
        userRepository.save(user);
        sessionRevoker.revokeAllForUser(user.id());

        auditPublisher.publish(
                AuditEvent.of(
                        actor.organizationId(),
                        actor.userId(),
                        actor.email(),
                        AuditActions.PASSWORD_CHANGED,
                        "User",
                        user.id().toString(),
                        "Senha alterada pelo próprio usuário; sessões revogadas."));
    }

    private User loadActor(Actor actor) {
        return userRepository
                .findById(actor.userId())
                .orElseThrow(
                        () -> new UnauthenticatedException("Usuário autenticado não encontrado."));
    }

    private static String validateName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            throw new BusinessRuleException("Nome é obrigatório.");
        }
        String trimmed = rawName.trim();
        if (trimmed.length() > User.MAX_NAME_LENGTH) {
            throw new BusinessRuleException(
                    "Nome deve ter no máximo " + User.MAX_NAME_LENGTH + " caracteres.");
        }
        return trimmed;
    }

    private static UserProfileView toView(User user) {
        return new UserProfileView(
                user.id(),
                user.name(),
                user.email(),
                user.status().name(),
                user.lastLoginAt(),
                user.createdAt(),
                user.updatedAt());
    }
}
