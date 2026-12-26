package com.opsmanager.shared.presentation.error;

import com.opsmanager.shared.presentation.filter.CorrelationIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.ProblemDetail;

/** Monta respostas de erro no padrão RFC 9457 com os campos extras code e traceId. */
public final class ProblemDetailFactory {

    public static final String TYPE_PREFIX = "https://opsmanager.dev/problems/";

    private ProblemDetailFactory() {}

    public static ProblemDetail create(ErrorCode code, String detail, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), detail);
        problem.setTitle(code.title());
        problem.setType(URI.create(TYPE_PREFIX + code.slug()));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("code", code.name());
        problem.setProperty("traceId", currentTraceId());
        return problem;
    }

    /**
     * Usa o correlation id da requisição atual ou gera um novo quando chamado fora de um filtro.
     */
    public static String currentTraceId() {
        String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
        return correlationId != null ? correlationId : UUID.randomUUID().toString();
    }
}
