package com.opsmanager.shared.presentation.error;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;

/**
 * Escreve um ProblemDetail diretamente na resposta, usado por handlers que rodam fora do
 * DispatcherServlet (ex.: AuthenticationEntryPoint e AccessDeniedHandler do Spring Security).
 */
public final class ProblemResponseWriter {

    private ProblemResponseWriter() {}

    public static void write(
            ObjectMapper objectMapper,
            HttpServletRequest request,
            HttpServletResponse response,
            ErrorCode code,
            String detail)
            throws IOException {
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(
                response.getOutputStream(), ProblemDetailFactory.create(code, detail, request));
    }
}
