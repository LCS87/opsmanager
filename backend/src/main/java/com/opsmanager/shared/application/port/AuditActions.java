package com.opsmanager.shared.application.port;

/** Catálogo de ações auditáveis (docs/05, seção 4). */
public final class AuditActions {

    // Autenticação e sessão
    public static final String USER_REGISTERED = "USER_REGISTERED";
    public static final String USER_LOGGED_IN = "USER_LOGGED_IN";
    public static final String LOGIN_FAILED = "LOGIN_FAILED";
    public static final String USER_LOGGED_OUT = "USER_LOGGED_OUT";
    public static final String ACCOUNT_LOCKED = "ACCOUNT_LOCKED";
    public static final String TOKEN_REFRESHED = "TOKEN_REFRESHED";
    public static final String REFRESH_TOKEN_REUSE_DETECTED = "REFRESH_TOKEN_REUSE_DETECTED";
    public static final String ORGANIZATION_SWITCHED = "ORGANIZATION_SWITCHED";
    public static final String PASSWORD_CHANGED = "PASSWORD_CHANGED";

    // Usuários
    public static final String USER_PROFILE_UPDATED = "USER_PROFILE_UPDATED";

    // Organização, configurações, departamentos, membros e convites
    public static final String ORGANIZATION_CREATED = "ORGANIZATION_CREATED";
    public static final String ORGANIZATION_UPDATED = "ORGANIZATION_UPDATED";
    public static final String SLA_POLICY_UPDATED = "SLA_POLICY_UPDATED";
    public static final String DEPARTMENT_CREATED = "DEPARTMENT_CREATED";
    public static final String DEPARTMENT_UPDATED = "DEPARTMENT_UPDATED";
    public static final String DEPARTMENT_DEACTIVATED = "DEPARTMENT_DEACTIVATED";
    public static final String INVITATION_CREATED = "INVITATION_CREATED";
    public static final String INVITATION_REVOKED = "INVITATION_REVOKED";
    public static final String INVITATION_ACCEPTED = "INVITATION_ACCEPTED";
    public static final String MEMBER_UPDATED = "MEMBER_UPDATED";
    public static final String MEMBER_ROLE_CHANGED = "MEMBER_ROLE_CHANGED";
    public static final String MEMBER_DEPARTMENT_CHANGED = "MEMBER_DEPARTMENT_CHANGED";
    public static final String MEMBER_DISABLED = "MEMBER_DISABLED";
    public static final String MEMBER_REACTIVATED = "MEMBER_REACTIVATED";

    private AuditActions() {}
}
