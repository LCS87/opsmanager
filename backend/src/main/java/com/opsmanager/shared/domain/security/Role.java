package com.opsmanager.shared.domain.security;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** Papéis de uma membership e respectivas permissões (docs/05, seção 3). */
public enum Role {
    ORG_ADMIN,
    MANAGER,
    AGENT,
    REQUESTER,
    AUDITOR;

    private static final Map<Role, Set<Permission>> PERMISSIONS = buildMatrix();

    private static Map<Role, Set<Permission>> buildMatrix() {
        Map<Role, Set<Permission>> matrix = new EnumMap<>(Role.class);
        matrix.put(ORG_ADMIN, Collections.unmodifiableSet(EnumSet.allOf(Permission.class)));
        matrix.put(
                MANAGER,
                permissions(
                        Permission.ASSETS_READ,
                        Permission.ASSETS_WRITE,
                        Permission.ASSETS_RETIRE,
                        Permission.ORDERS_READ_ALL,
                        Permission.ORDERS_READ_OWN,
                        Permission.ORDERS_CREATE,
                        Permission.ORDERS_TRIAGE,
                        Permission.ORDERS_ASSIGN,
                        Permission.ORDERS_WORK,
                        Permission.ORDERS_CANCEL,
                        Permission.ORDERS_CLOSE,
                        Permission.COMMENTS_INTERNAL,
                        Permission.DASHBOARDS_READ,
                        Permission.REPORTS_EXPORT));
        matrix.put(
                AGENT,
                permissions(
                        Permission.ASSETS_READ,
                        Permission.ASSETS_WRITE,
                        Permission.ORDERS_READ_OWN,
                        Permission.ORDERS_CREATE,
                        Permission.ORDERS_WORK,
                        Permission.COMMENTS_INTERNAL,
                        Permission.DASHBOARDS_READ));
        matrix.put(
                REQUESTER,
                permissions(
                        Permission.ORDERS_READ_OWN,
                        Permission.ORDERS_CREATE,
                        Permission.ORDERS_CANCEL,
                        Permission.ORDERS_CLOSE));
        matrix.put(
                AUDITOR,
                permissions(
                        Permission.ASSETS_READ,
                        Permission.ORDERS_READ_ALL,
                        Permission.ORDERS_READ_OWN,
                        Permission.DASHBOARDS_READ,
                        Permission.REPORTS_EXPORT,
                        Permission.AUDIT_READ));
        return Collections.unmodifiableMap(matrix);
    }

    private static Set<Permission> permissions(Permission... permissions) {
        return Collections.unmodifiableSet(EnumSet.copyOf(Set.of(permissions)));
    }

    public Set<Permission> permissions() {
        return PERMISSIONS.get(this);
    }

    public boolean has(Permission permission) {
        return PERMISSIONS.get(this).contains(permission);
    }

    public String authority() {
        return "ROLE_" + name();
    }
}
