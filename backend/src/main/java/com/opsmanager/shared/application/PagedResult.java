package com.opsmanager.shared.application;

import java.util.List;
import java.util.function.Function;

/**
 * Resultado paginado genérico da camada de aplicação, independente de framework.
 *
 * @param <T> tipo dos itens
 */
public record PagedResult<T>(
        List<T> content, int page, int size, long totalElements, int totalPages) {

    public PagedResult {
        content = List.copyOf(content);
        if (page < 0) {
            throw new IllegalArgumentException("page deve ser >= 0");
        }
        if (size < 1) {
            throw new IllegalArgumentException("size deve ser >= 1");
        }
        if (totalElements < 0) {
            throw new IllegalArgumentException("totalElements deve ser >= 0");
        }
        if (totalPages < 0) {
            throw new IllegalArgumentException("totalPages deve ser >= 0");
        }
    }

    public static <T> PagedResult<T> of(List<T> content, int page, int size, long totalElements) {
        int totalPages = (int) Math.ceil((double) totalElements / size);
        return new PagedResult<>(content, page, size, totalElements, totalPages);
    }

    public <R> PagedResult<R> map(Function<? super T, ? extends R> mapper) {
        List<R> mapped = content.stream().<R>map(mapper).toList();
        return new PagedResult<>(mapped, page, size, totalElements, totalPages);
    }
}
