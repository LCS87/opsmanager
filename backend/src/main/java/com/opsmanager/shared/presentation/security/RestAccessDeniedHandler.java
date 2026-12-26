package com.opsmanager.shared.presentation.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.opsmanager.shared.presentation.error.ErrorCode;
import com.opsmanager.shared.presentation.error.ProblemResponseWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;

/** Responde 403 no formato ProblemDetail quando o usuário autenticado não tem permissão. */
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    public RestAccessDeniedHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void handle(
            HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex)
            throws IOException {
        ProblemResponseWriter.write(
                objectMapper,
                request,
                response,
                ErrorCode.ACCESS_DENIED,
                "Você não tem permissão para realizar esta operação.");
    }
}
