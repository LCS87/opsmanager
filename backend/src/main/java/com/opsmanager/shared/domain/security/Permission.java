package com.opsmanager.shared.domain.security;

/**
 * Permissões granulares da matriz RBAC (docs/05-seguranca-e-multi-tenancy.md, seção 3). O nome da
 * constante é o identificador lógico e {@link #authority()} é o valor usado nas authorities do
 * Spring Security.
 */
public enum Permission {
    ORG_SETTINGS_WRITE("org:settings:write"),
    MEMBERS_MANAGE("members:manage"),
    DEPARTMENTS_MANAGE("departments:manage"),
    INVITATIONS_MANAGE("invitations:manage"),
    ASSETS_READ("assets:read"),
    ASSETS_WRITE("assets:write"),
    ASSETS_RETIRE("assets:retire"),
    ORDERS_READ_ALL("orders:read:all"),
    ORDERS_READ_OWN("orders:read:own"),
    ORDERS_CREATE("orders:create"),
    ORDERS_TRIAGE("orders:triage"),
    ORDERS_ASSIGN("orders:assign"),
    ORDERS_WORK("orders:work"),
    ORDERS_CANCEL("orders:cancel"),
    ORDERS_CLOSE("orders:close"),
    COMMENTS_INTERNAL("comments:internal"),
    DASHBOARDS_READ("dashboards:read"),
    REPORTS_EXPORT("reports:export"),
    AUDIT_READ("audit:read");

    private final String authority;

    Permission(String authority) {
        this.authority = authority;
    }

    public String authority() {
        return authority;
    }
}
