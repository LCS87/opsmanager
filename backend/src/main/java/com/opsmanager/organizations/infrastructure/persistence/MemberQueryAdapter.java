package com.opsmanager.organizations.infrastructure.persistence;

import com.opsmanager.organizations.application.port.out.MemberQueryPort;
import com.opsmanager.organizations.application.query.MemberSearchCriteria;
import com.opsmanager.organizations.application.query.MemberView;
import com.opsmanager.shared.application.PagedResult;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Read model paginado de membros: join SQL de memberships + users + departments, sempre com filtro
 * explícito por organization_id (o organizationId vem do ator autenticado).
 */
@Component
public class MemberQueryAdapter implements MemberQueryPort {

    private static final String SELECT_COLUMNS =
            "select m.id, m.user_id, u.name, u.email, m.role, m.status, m.department_id,"
                    + " d.name as department_name, m.created_at, m.updated_at ";
    private static final String FROM_AND_JOINS =
            "from memberships m join users u on u.id = m.user_id"
                    + " left join departments d on d.id = m.department_id"
                    + " and d.organization_id = m.organization_id ";
    private static final RowMapper<MemberView> ROW_MAPPER =
            (rs, rowNum) -> {
                UUID departmentId = rs.getObject("department_id", UUID.class);
                OffsetDateTime createdAt = rs.getObject("created_at", OffsetDateTime.class);
                OffsetDateTime updatedAt = rs.getObject("updated_at", OffsetDateTime.class);
                return new MemberView(
                        rs.getObject("id", UUID.class),
                        rs.getObject("user_id", UUID.class),
                        rs.getString("name"),
                        rs.getString("email"),
                        rs.getString("role"),
                        rs.getString("status"),
                        departmentId,
                        rs.getString("department_name"),
                        createdAt.toInstant(),
                        updatedAt.toInstant());
            };

    private final NamedParameterJdbcTemplate jdbc;

    public MemberQueryAdapter(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public PagedResult<MemberView> search(MemberSearchCriteria criteria) {
        StringBuilder where = new StringBuilder("where m.organization_id = :organizationId ");
        MapSqlParameterSource params =
                new MapSqlParameterSource("organizationId", criteria.organizationId());
        appendFilters(criteria, where, params);

        String countSql = "select count(*) " + FROM_AND_JOINS + where;
        Long total = jdbc.queryForObject(countSql, params, Long.class);
        long totalElements = total == null ? 0L : total;

        String dataSql =
                SELECT_COLUMNS
                        + FROM_AND_JOINS
                        + where
                        + "order by u.name asc, u.email asc, m.id asc limit :limit offset :offset";
        params.addValue("limit", criteria.size());
        params.addValue("offset", (long) criteria.page() * criteria.size());
        List<MemberView> content = jdbc.query(dataSql, params, ROW_MAPPER);
        return PagedResult.of(content, criteria.page(), criteria.size(), totalElements);
    }

    @Override
    public Optional<MemberView> findById(UUID organizationId, UUID membershipId) {
        MapSqlParameterSource params =
                new MapSqlParameterSource("organizationId", organizationId)
                        .addValue("membershipId", membershipId);
        String sql =
                SELECT_COLUMNS
                        + FROM_AND_JOINS
                        + "where m.organization_id = :organizationId and m.id = :membershipId";
        return jdbc.query(sql, params, ROW_MAPPER).stream().findFirst();
    }

    private static void appendFilters(
            MemberSearchCriteria criteria, StringBuilder where, MapSqlParameterSource params) {
        if (criteria.role() != null) {
            where.append("and m.role = :role ");
            params.addValue("role", criteria.role());
        }
        if (criteria.status() != null) {
            where.append("and m.status = :status ");
            params.addValue("status", criteria.status());
        }
        if (criteria.departmentId() != null) {
            where.append("and m.department_id = :departmentId ");
            params.addValue("departmentId", criteria.departmentId());
        }
        if (criteria.q() != null && !criteria.q().isBlank()) {
            where.append("and (u.name ilike :q or u.email ilike :q) ");
            params.addValue(
                    "q", "%" + escapeLike(criteria.q().trim().toLowerCase(Locale.ROOT)) + "%");
        }
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
