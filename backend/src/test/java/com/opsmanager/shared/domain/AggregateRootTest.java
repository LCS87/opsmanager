package com.opsmanager.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class AggregateRootTest {

    private static final Instant NOW = Instant.parse("2026-01-01T12:00:00Z");

    @Test
    void registraEventosEDevolveVisaoImutavel() {
        TestAggregate aggregate = new TestAggregate("ativo-1");
        assertThat(aggregate.id()).isEqualTo("ativo-1");
        assertThat(aggregate.domainEvents()).isEmpty();

        aggregate.change();

        assertThat(aggregate.domainEvents()).hasSize(1);
        assertThat(aggregate.domainEvents().getFirst().occurredAt()).isEqualTo(NOW);
        assertThatThrownBy(() -> aggregate.domainEvents().add(new TestEvent()))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void pullRetornaCopiaImutavelELimpaOsEventosPendentes() {
        TestAggregate aggregate = new TestAggregate("ativo-1");
        aggregate.change();
        aggregate.change();

        var pulled = aggregate.pullDomainEvents();

        assertThat(pulled).hasSize(2);
        assertThat(aggregate.domainEvents()).isEmpty();
        assertThatThrownBy(() -> pulled.add(new TestEvent()))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejeitaEventoNulo() {
        TestAggregate aggregate = new TestAggregate("ativo-1");

        assertThatThrownBy(() -> aggregate.register(null)).isInstanceOf(NullPointerException.class);
    }

    private record TestEvent() implements DomainEvent {
        @Override
        public Instant occurredAt() {
            return NOW;
        }
    }

    private static final class TestAggregate extends AggregateRoot<String> {

        private final String id;

        private TestAggregate(String id) {
            this.id = id;
        }

        @Override
        public String id() {
            return id;
        }

        void change() {
            registerEvent(new TestEvent());
        }

        void register(DomainEvent event) {
            registerEvent(event);
        }
    }
}
