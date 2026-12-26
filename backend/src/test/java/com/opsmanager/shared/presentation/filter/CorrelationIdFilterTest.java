package com.opsmanager.shared.presentation.filter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTest {

    private static final String UUID_PATTERN =
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void geraIdQuandoAusenteEcolocaNoMdcEDisponibilizaNaResposta() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/qualquer");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> mdcDuringChain = new AtomicReference<>();

        filter.doFilter(
                request,
                response,
                (req, res) -> mdcDuringChain.set(MDC.get(CorrelationIdFilter.MDC_KEY)));

        assertThat(mdcDuringChain.get()).matches(UUID_PATTERN);
        assertThat(response.getHeader(CorrelationIdFilter.HEADER)).isEqualTo(mdcDuringChain.get());
        assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void reaproveitaIdValidoRecebidoNoHeader() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/qualquer");
        request.addHeader(CorrelationIdFilter.HEADER, "req-abc-123_ok");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> mdcDuringChain = new AtomicReference<>();

        filter.doFilter(
                request,
                response,
                (req, res) -> mdcDuringChain.set(MDC.get(CorrelationIdFilter.MDC_KEY)));

        assertThat(mdcDuringChain.get()).isEqualTo("req-abc-123_ok");
        assertThat(response.getHeader(CorrelationIdFilter.HEADER)).isEqualTo("req-abc-123_ok");
        assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void substituiIdInvalidoPorNovoUuid() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/qualquer");
        request.addHeader(CorrelationIdFilter.HEADER, "inválido com espaços!");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> {});

        assertThat(response.getHeader(CorrelationIdFilter.HEADER))
                .matches(UUID_PATTERN)
                .isNotEqualTo("inválido com espaços!");
    }
}
