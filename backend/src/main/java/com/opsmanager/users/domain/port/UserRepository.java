package com.opsmanager.users.domain.port;

import com.opsmanager.users.domain.model.User;
import java.util.Optional;
import java.util.UUID;

/** Porta de persistência do agregado User (identidade global). */
public interface UserRepository {

    Optional<User> findById(UUID id);

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    User save(User user);
}
