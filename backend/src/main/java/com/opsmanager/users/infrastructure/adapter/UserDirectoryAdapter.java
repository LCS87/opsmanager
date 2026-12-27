package com.opsmanager.users.infrastructure.adapter;

import com.opsmanager.organizations.application.port.out.UserDirectory;
import com.opsmanager.organizations.application.port.out.UserInfo;
import com.opsmanager.users.domain.model.User;
import com.opsmanager.users.domain.port.UserRepository;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Implementação da porta {@code organizations.UserDirectory} sobre o repositório de usuários. */
@Component
public class UserDirectoryAdapter implements UserDirectory {

    private final UserRepository userRepository;
    private final Clock clock;

    public UserDirectoryAdapter(UserRepository userRepository, Clock clock) {
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Override
    public Optional<UserInfo> findByEmail(String email) {
        return userRepository.findByEmail(email).map(UserDirectoryAdapter::toInfo);
    }

    @Override
    public Optional<UserInfo> findById(UUID id) {
        return userRepository.findById(id).map(UserDirectoryAdapter::toInfo);
    }

    @Override
    public UserInfo createUser(String name, String email, String passwordHash) {
        User user = User.register(name, email, passwordHash, clock.instant());
        return toInfo(userRepository.save(user));
    }

    private static UserInfo toInfo(User user) {
        return new UserInfo(user.id(), user.name(), user.email());
    }
}
