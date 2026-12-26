package com.opsmanager.shared.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class PagedResultTest {

    @Test
    void calculaTotalDePaginas() {
        PagedResult<String> result = PagedResult.of(List.of("a", "b"), 0, 2, 5);

        assertThat(result.content()).containsExactly("a", "b");
        assertThat(result.page()).isZero();
        assertThat(result.size()).isEqualTo(2);
        assertThat(result.totalElements()).isEqualTo(5);
        assertThat(result.totalPages()).isEqualTo(3);
    }

    @Test
    void listaVaziaGeraZeroPaginas() {
        PagedResult<String> result = PagedResult.of(List.of(), 0, 20, 0);

        assertThat(result.content()).isEmpty();
        assertThat(result.totalPages()).isZero();
    }

    @Test
    void mapTransformaConteudoEPreservaMetadados() {
        PagedResult<String> original = PagedResult.of(List.of("a", "b"), 1, 2, 5);

        PagedResult<String> mapped = original.map(String::toUpperCase);

        assertThat(mapped.content()).containsExactly("A", "B");
        assertThat(mapped.page()).isEqualTo(1);
        assertThat(mapped.size()).isEqualTo(2);
        assertThat(mapped.totalElements()).isEqualTo(5);
        assertThat(mapped.totalPages()).isEqualTo(3);
    }

    @Test
    void rejeitaParametrosInvalidos() {
        assertThatThrownBy(() -> new PagedResult<>(List.of(), -1, 10, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("page");
        assertThatThrownBy(() -> new PagedResult<>(List.of(), 0, 0, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("size");
        assertThatThrownBy(() -> new PagedResult<>(List.of(), 0, 10, -1, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("totalElements");
        assertThatThrownBy(() -> new PagedResult<>(List.of(), 0, 10, 0, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("totalPages");
    }
}
