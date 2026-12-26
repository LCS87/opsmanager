package com.opsmanager.shared.presentation.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.opsmanager.shared.presentation.error.ErrorCode;
import com.opsmanager.shared.presentation.error.ProblemResponseWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

/** Responde 401 no formato ProblemDetail quando a requisição não está autenticada. */
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    public RestAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException)
            throws IOException {
        ProblemResponseWriter.write(
                objectMapper,
                request,
                response,
                ErrorCode.UNAUTHENTICATED,
                "Autenticação necessária para acessar este recurso.");
    }
}
