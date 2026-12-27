package com.opsmanager.users.infrastructure.adapter;

import com.opsmanager.auth.application.port.out.UserAccount;
import com.opsmanager.auth.application.port.out.UserAccountPort;
import com.opsmanager.users.domain.model.User;
import com.opsmanager.users.domain.port.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Implementação da porta {@code auth.UserAccountPort} sobre o repositório de usuários. */
@Component
public class UserAccountAdapter implements UserAccountPort {

    private final UserRepository userRepository;
    private final Clock clock;

    public UserAccountAdapter(UserRepository userRepository, Clock clock) {
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Override
    public Optional<UserAccount> findByEmail(String email) {
        return userRepository.findByEmail(email).map(UserAccountAdapter::toAccount);
    }

    @Override
    public Optional<UserAccount> findById(UUID userId) {
        return userRepository.findById(userId).map(UserAccountAdapter::toAccount);
    }

    @Override
    public boolean existsByEmail(String email) {
        return userRepository.existsByEmail(email);
    }

    @Override
    public UserAccount createUser(String name, String email, String passwordHash) {
        User user = User.register(name, email, passwordHash, clock.instant());
        return toAccount(userRepository.save(user));
    }

    @Override
    public void recordLogin(UUID userId, Instant at) {
        userRepository
                .findById(userId)
                .ifPresent(user -> {
                    user.recordLogin(at);
                    userRepository.save(user);
                });
    }

    private static UserAccount toAccount(User user) {
        return new UserAccount(
                user.id(), user.name(), user.email(), user.passwordHash(), user.isActive());
    }
}
