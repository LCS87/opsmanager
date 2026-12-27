package com.opsmanager.organizations.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.opsmanager.shared.domain.security.Role;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Ciclo de vida de uma membership. */
class MembershipTest {

    private static final Instant NOW = Instant.parse("2026-01-10T12:00:00Z");
    private static final UUID ORG_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();

    @Test
    void createIniciaAtivaESofreAlteracoes() {
        Membership membership = Membership.create(ORG_ID, USER_ID, null, Role.AGENT, NOW);

        assertThat(membership.id()).isNotNull();
        assertThat(membership.organizationId()).isEqualTo(ORG_ID);
        assertThat(membership.userId()).isEqualTo(USER_ID);
        assertThat(membership.departmentId()).isNull();
        assertThat(membership.role()).isEqualTo(Role.AGENT);
        assertThat(membership.status()).isEqualTo(MembershipStatus.ACTIVE);
        assertThat(membership.isActive()).isTrue();
        assertThat(membership.createdAt()).isEqualTo(NOW);
        assertThat(membership.updatedAt()).isEqualTo(NOW);

        UUID dept = UUID.randomUUID();
        Instant t2 = NOW.plusSeconds(10);
        membership.changeRole(Role.MANAGER, t2);
        assertThat(membership.role()).isEqualTo(Role.MANAGER);
        assertThat(membership.updatedAt()).isEqualTo(t2);

        Instant t3 = NOW.plusSeconds(20);
        membership.changeDepartment(dept, t3);
        assertThat(membership.departmentId()).isEqualTo(dept);
        assertThat(membership.updatedAt()).isEqualTo(t3);

        Instant t4 = NOW.plusSeconds(30);
        membership.disable(t4);
        assertThat(membership.status()).isEqualTo(MembershipStatus.DISABLED);
        assertThat(membership.isActive()).isFalse();
        assertThat(membership.updatedAt()).isEqualTo(t4);

        Instant t5 = NOW.plusSeconds(40);
        membership.activate(t5);
        assertThat(membership.status()).isEqualTo(MembershipStatus.ACTIVE);
        assertThat(membership.isActive()).isTrue();
        assertThat(membership.updatedAt()).isEqualTo(t5);
    }

    @Test
    void reconstitutePreservaEstadoDesativado() {
        UUID id = UUID.randomUUID();
        UUID dept = UUID.randomUUID();
        Membership membership =
                Membership.reconstitute(
                        id,
                        ORG_ID,
                        USER_ID,
                        dept,
                        Role.AUDITOR,
                        MembershipStatus.DISABLED,
                        NOW,
                        NOW.plusSeconds(5));

        assertThat(membership.id()).isEqualTo(id);
        assertThat(membership.departmentId()).isEqualTo(dept);
        assertThat(membership.role()).isEqualTo(Role.AUDITOR);
        assertThat(membership.status()).isEqualTo(MembershipStatus.DISABLED);
        assertThat(membership.isActive()).isFalse();
        assertThat(membership.createdAt()).isEqualTo(NOW);
        assertThat(membership.updatedAt()).isEqualTo(NOW.plusSeconds(5));
    }

    @Test
    void exigeArgumentosObrigatorios() {
        Membership membership = Membership.create(ORG_ID, USER_ID, null, Role.AGENT, NOW);

        assertThatThrownBy(() -> Membership.create(ORG_ID, USER_ID, null, Role.AGENT, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> membership.changeRole(null, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> membership.changeRole(Role.MANAGER, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> membership.changeDepartment(UUID.randomUUID(), null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> membership.disable(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> membership.activate(null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() ->
                        Membership.reconstitute(
                                null,
                                ORG_ID,
                                USER_ID,
                                null,
                                Role.AGENT,
                                MembershipStatus.ACTIVE,
                                NOW,
                                NOW))
                .isInstanceOf(NullPointerException.class);
    }
}
