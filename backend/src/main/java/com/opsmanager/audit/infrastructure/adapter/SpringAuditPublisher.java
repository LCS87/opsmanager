package com.opsmanager.audit.infrastructure.adapter;

import com.opsmanager.audit.application.event.AuditRecordRequested;
import com.opsmanager.shared.application.port.AuditEvent;
import com.opsmanager.shared.application.port.AuditPublisher;
import com.opsmanager.shared.application.web.ClientIpResolver;
import com.opsmanager.shared.presentation.filter.CorrelationIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Publica eventos de auditoria no barramento Spring, enriquecidos com IP, user-agent e correl. */
@Component
public class SpringAuditPublisher implements AuditPublisher {

    private final ApplicationEventPublisher publisher;
    private final TransactionTemplate requiresNew;

    public SpringAuditPublisher(
            ApplicationEventPublisher publisher, PlatformTransactionManager transactionManager) {
        this.publisher = publisher;
        this.requiresNew = new TransactionTemplate(transactionManager);
        this.requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public void publish(AuditEvent event) {
        publisher.publishEvent(enrich(event));
    }

    @Override
    public void publishIndependently(AuditEvent event) {
        AuditRecordRequested request = enrich(event);
        requiresNew.executeWithoutResult(status -> publisher.publishEvent(request));
    }

    private static AuditRecordRequested enrich(AuditEvent event) {
        String ipAddress = null;
        String userAgent = null;
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            HttpServletRequest request = servletAttributes.getRequest();
            ipAddress =
                    ClientIpResolver.resolve(
                            request.getHeader(ClientIpResolver.FORWARDED_FOR_HEADER),
                            request.getRemoteAddr());
            userAgent = request.getHeader(HttpHeaders.USER_AGENT);
        }
        String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
        return new AuditRecordRequested(event, ipAddress, userAgent, correlationId);
    }
}
