package com.opsmanager.audit.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.opsmanager.audit.application.query.SearchAuditLogsQuery;
import com.opsmanager.shared.application.exception.BusinessRuleException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Validação dos critérios de busca de auditoria (domínio e aplicação). */
class AuditSearchCriteriaTest {

    private static final UUID ORG_ID = UUID.randomUUID();
    private static final Instant FROM = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2026-01-31T23:59:59Z");

    @Test
    void criteriosNormalizamFiltrosEmBrancoETrimamOsDemais() {
        AuditSearchCriteria criteria =
                new AuditSearchCriteria(
                        ORG_ID, null, "  DEPARTMENT_UPDATED  ", "   ", " id-1 ", FROM, TO, 0, 20);

        assertThat(criteria.organizationId()).isEqualTo(ORG_ID);
        assertThat(criteria.action()).isEqualTo("DEPARTMENT_UPDATED");
        assertThat(criteria.entityType()).isNull();
        assertThat(criteria.entityId()).isEqualTo("id-1");
        assertThat(criteria.from()).isEqualTo(FROM);
        assertThat(criteria.to()).isEqualTo(TO);
        assertThat(criteria.page()).isZero();
        assertThat(criteria.size()).isEqualTo(20);
    }

    @Test
    void criteriosAceitamFiltrosNulos() {
        AuditSearchCriteria criteria =
                new AuditSearchCriteria(ORG_ID, null, null, null, null, null, null, 1, 100);

        assertThat(criteria.action()).isNull();
        assertThat(criteria.entityType()).isNull();
        assertThat(criteria.entityId()).isNull();
        assertThat(criteria.page()).isEqualTo(1);
        assertThat(criteria.size()).isEqualTo(100);
    }

    @Test
    void criteriosRejeitamOrganizationIdAusenteEPaginacaoInvalida() {
        assertThatThrownBy(() ->
                        new AuditSearchCriteria(null, null, null, null, null, null, null, 0, 20))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("organizationId");
        assertThatThrownBy(() ->
                        new AuditSearchCriteria(ORG_ID, null, null, null, null, null, null, -1, 20))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("page");
        assertThatThrownBy(() ->
                        new AuditSearchCriteria(ORG_ID, null, null, null, null, null, null, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("size");
        assertThatThrownBy(() ->
                        new AuditSearchCriteria(ORG_ID, null, null, null, null, null, null, 0, 101))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("size");
    }

    @Test
    void queryDaAplicacaoValidaPaginacaoComRegraDeNegocio() {
        SearchAuditLogsQuery query =
                new SearchAuditLogsQuery(null, "ACTION", "Entity", "1", FROM, TO, 0, 20);

        assertThat(query.action()).isEqualTo("ACTION");
        assertThat(query.page()).isZero();
        assertThat(query.size()).isEqualTo(20);

        assertThatThrownBy(
                        () -> new SearchAuditLogsQuery(null, null, null, null, null, null, -1, 20))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("page");
        assertThatThrownBy(() -> new SearchAuditLogsQuery(null, null, null, null, null, null, 0, 0))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("size");
        assertThatThrownBy(
                        () -> new SearchAuditLogsQuery(null, null, null, null, null, null, 0, 101))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("size");
    }
}
