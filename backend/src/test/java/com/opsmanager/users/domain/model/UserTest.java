package com.opsmanager.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Regras da identidade global do usuário. */
class UserTest {

    private static final Instant NOW = Instant.parse("2026-01-10T12:00:00Z");

    @Test
    void registerNormalizaNomeEEmailEIniciaAtivo() {
        User user = User.register("  Ana Souza  ", "  Ana@Example.com  ", "hash-1", NOW);

        assertThat(user.id()).isNotNull();
        assertThat(user.name()).isEqualTo("Ana Souza");
        assertThat(user.email()).isEqualTo("Ana@Example.com");
        assertThat(user.passwordHash()).isEqualTo("hash-1");
        assertThat(user.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.isActive()).isTrue();
        assertThat(user.lastLoginAt()).isNull();
        assertThat(user.createdAt()).isEqualTo(NOW);
        assertThat(user.updatedAt()).isEqualTo(NOW);
    }

    @Test
    void updateNameChangePasswordERecordLoginAtualizamEstado() {
        User user = User.register("Ana", "ana@example.com", "hash-1", NOW);
        Instant t2 = NOW.plusSeconds(10);
        Instant t3 = NOW.plusSeconds(20);
        Instant t4 = NOW.plusSeconds(30);

        user.updateName("  Ana Maria  ", t2);
        assertThat(user.name()).isEqualTo("Ana Maria");
        assertThat(user.updatedAt()).isEqualTo(t2);

        user.changePassword("hash-2", t3);
        assertThat(user.passwordHash()).isEqualTo("hash-2");
        assertThat(user.updatedAt()).isEqualTo(t3);

        user.recordLogin(t4);
        assertThat(user.lastLoginAt()).isEqualTo(t4);
        assertThat(user.updatedAt()).isEqualTo(t4);
    }

    @Test
    void disableEActivateAlteramStatus() {
        User user = User.register("Ana", "ana@example.com", "hash-1", NOW);

        user.disable(NOW.plusSeconds(1));
        assertThat(user.status()).isEqualTo(UserStatus.DISABLED);
        assertThat(user.isActive()).isFalse();

        user.activate(NOW.plusSeconds(2));
        assertThat(user.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.isActive()).isTrue();
    }

    @Test
    void rejeitaNomeInvalido() {
        assertThatThrownBy(() -> User.register(null, "ana@example.com", "hash", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nome é obrigatório.");
        assertThatThrownBy(() -> User.register("   ", "ana@example.com", "hash", NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> User.register("x".repeat(121), "ana@example.com", "hash", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no máximo 120");

        User user = User.register("Ana", "ana@example.com", "hash", NOW);
        assertThatThrownBy(() -> user.updateName(" ", NOW.plusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(user.name()).isEqualTo("Ana");
    }

    @Test
    void rejeitaEmailInvalido() {
        assertThatThrownBy(() -> User.register("Ana", null, "hash", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("E-mail inválido.");
        assertThatThrownBy(() -> User.register("Ana", "  ", "hash", NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> User.register("Ana", "sem-arroba", "hash", NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                        () -> User.register("Ana", "a".repeat(155) + "@example.com", "hash", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("E-mail deve ter no máximo 160 caracteres.");
    }

    @Test
    void exigeArgumentosObrigatorios() {
        assertThatThrownBy(() -> User.register("Ana", "ana@example.com", null, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> User.register("Ana", "ana@example.com", "hash", null))
                .isInstanceOf(NullPointerException.class);

        User user = User.register("Ana", "ana@example.com", "hash", NOW);
        assertThatThrownBy(() -> user.changePassword(null, NOW.plusSeconds(1)))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> user.recordLogin(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> user.disable(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> user.activate(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> user.updateName("Ana", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void reconstitutePreservaEstado() {
        UUID id = UUID.randomUUID();
        Instant lastLogin = NOW.plusSeconds(100);
        Instant updated = NOW.plusSeconds(200);
        User user =
                User.reconstitute(
                        id,
                        "Ana",
                        "ana@example.com",
                        "hash",
                        UserStatus.DISABLED,
                        lastLogin,
                        NOW,
                        updated);

        assertThat(user.id()).isEqualTo(id);
        assertThat(user.name()).isEqualTo("Ana");
        assertThat(user.email()).isEqualTo("ana@example.com");
        assertThat(user.passwordHash()).isEqualTo("hash");
        assertThat(user.status()).isEqualTo(UserStatus.DISABLED);
        assertThat(user.lastLoginAt()).isEqualTo(lastLogin);
        assertThat(user.createdAt()).isEqualTo(NOW);
        assertThat(user.updatedAt()).isEqualTo(updated);
    }
}
