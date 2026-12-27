package com.opsmanager.organizations.infrastructure.adapter;

import com.opsmanager.auth.application.port.out.MembershipDirectoryPort;
import com.opsmanager.auth.application.port.out.MembershipSnapshot;
import com.opsmanager.shared.domain.security.Role;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Implementação da porta {@code auth.MembershipDirectoryPort}: consulta memberships ativas com
 * organização ativa usando SQL explícito, funcionando tanto em sessões de tenant quanto root
 * (login, refresh e filtro JWT).
 */
@Component
public class MembershipDirectoryAdapter implements MembershipDirectoryPort {

    private static final String BASE_SQL =
            "select m.organization_id, o.name as organization_name, o.slug as organization_slug,"
                    + " m.role, m.department_id"
                    + " from memberships m join organizations o on o.id = m.organization_id"
                    + " where m.user_id = :userId and m.status = 'ACTIVE' and o.status = 'ACTIVE' ";
    private static final RowMapper<MembershipSnapshot> ROW_MAPPER =
            (rs, rowNum) ->
                    new MembershipSnapshot(
                            rs.getObject("organization_id", UUID.class),
                            rs.getString("organization_name"),
                            rs.getString("organization_slug"),
                            Role.valueOf(rs.getString("role")),
                            rs.getObject("department_id", UUID.class));

    private final NamedParameterJdbcTemplate jdbc;

    public MembershipDirectoryAdapter(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<MembershipSnapshot> findActiveByUserId(UUID userId) {
        MapSqlParameterSource params = new MapSqlParameterSource("userId", userId);
        String sql = BASE_SQL + "order by m.created_at asc, o.name asc";
        return jdbc.query(sql, params, ROW_MAPPER);
    }

    @Override
    public Optional<MembershipSnapshot> findActive(UUID userId, UUID organizationId) {
        MapSqlParameterSource params =
                new MapSqlParameterSource("userId", userId)
                        .addValue("organizationId", organizationId);
        String sql = BASE_SQL + "and m.organization_id = :organizationId";
        return jdbc.query(sql, params, ROW_MAPPER).stream().findFirst();
    }
}
