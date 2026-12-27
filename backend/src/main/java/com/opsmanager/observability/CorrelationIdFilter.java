package com.opsmanager.observability;

import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.UUID;

/**
 * Filtro que gera um correlationId único por request e o injeta no MDC (MDC = Mapped Diagnostic Context).
 * Também lê o header X-Request-Id se existir, otherwise gera um UUID v4.
 * O correlationId é propagado para logs (via slf4j-mdc) e para o Redis quando necessário.
 */
@Component
public class CorrelationIdFilter extends OncePerRequestFilter {

    private static final String REQUEST_ID_HEADER = "X-Request-Id";
    private static final String CORRELATION_ID_KEY = "correlationId";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        // Tenta pegar o correlationId do header X-Request-Id
        String correlationId = request.getHeader(REQUEST_ID_HEADER);

        if (correlationId == null || correlationId.isBlank()) {
            // Gera um novo correlationId se não existir
            correlationId = UUID.randomUUID().toString();
        }

        // Injeta no MDC
        MDC.put(CORRELATION_ID_KEY, correlationId);

        // Define o header na resposta para o cliente também poder usar
        response.setHeader(REQUEST_ID_HEADER, correlationId);

        try {
            filterChain.doFilter(request, response);
        } finally {
            // Remove do MDC após o request ser processado
            MDC.remove(CORRELATION_ID_KEY);
        }
    }
}