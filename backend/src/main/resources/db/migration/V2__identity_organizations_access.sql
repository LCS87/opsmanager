-- M1: identidade, organizacoes, membros, departamentos, convites, politicas de SLA e auditoria.
-- Todas as tabelas de negocio possuem organization_id NOT NULL e sao filtradas pelo @TenantId
-- do Hibernate (exceto organizations, users e audit_logs, que sao globais ou tem org opcional).

CREATE TABLE organizations (
    id uuid PRIMARY KEY,
    name varchar(120) NOT NULL,
    slug varchar(140) NOT NULL,
    document varchar(20),
    timezone varchar(64) NOT NULL,
    status varchar(20) NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL,
    CONSTRAINT uq_organizations_slug UNIQUE (slug),
    CONSTRAINT ck_organizations_status CHECK (status IN ('ACTIVE', 'SUSPENDED'))
);

CREATE TABLE users (
    id uuid PRIMARY KEY,
    name varchar(120) NOT NULL,
    email varchar(160) NOT NULL,
    password_hash varchar(100) NOT NULL,
    status varchar(20) NOT NULL,
    last_login_at timestamptz,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL,
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'DISABLED'))
);

CREATE TABLE departments (
    id uuid PRIMARY KEY,
    organization_id uuid NOT NULL REFERENCES organizations (id),
    name varchar(100) NOT NULL,
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL,
    CONSTRAINT uq_departments_org_name UNIQUE (organization_id, name)
);

CREATE INDEX idx_departments_organization ON departments (organization_id);

CREATE TABLE memberships (
    id uuid PRIMARY KEY,
    organization_id uuid NOT NULL REFERENCES organizations (id),
    user_id uuid NOT NULL REFERENCES users (id),
    department_id uuid REFERENCES departments (id),
    role varchar(20) NOT NULL,
    status varchar(20) NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL,
    CONSTRAINT uq_memberships_org_user UNIQUE (organization_id, user_id),
    CONSTRAINT ck_memberships_role
        CHECK (role IN ('ORG_ADMIN', 'MANAGER', 'AGENT', 'REQUESTER', 'AUDITOR')),
    CONSTRAINT ck_memberships_status CHECK (status IN ('ACTIVE', 'DISABLED'))
);

CREATE INDEX idx_memberships_user ON memberships (user_id);
CREATE INDEX idx_memberships_organization_status ON memberships (organization_id, status);

CREATE TABLE invitations (
    id uuid PRIMARY KEY,
    organization_id uuid NOT NULL REFERENCES organizations (id),
    email varchar(160) NOT NULL,
    role varchar(20) NOT NULL,
    department_id uuid REFERENCES departments (id),
    token_hash varchar(64) NOT NULL,
    invited_by uuid NOT NULL REFERENCES users (id),
    expires_at timestamptz NOT NULL,
    accepted_at timestamptz,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL,
    CONSTRAINT uq_invitations_token_hash UNIQUE (token_hash),
    CONSTRAINT ck_invitations_role
        CHECK (role IN ('MANAGER', 'AGENT', 'REQUESTER', 'AUDITOR'))
);

CREATE INDEX idx_invitations_organization ON invitations (organization_id, created_at DESC);
CREATE INDEX idx_invitations_organization_email ON invitations (organization_id, email);

CREATE TABLE sla_policies (
    id uuid PRIMARY KEY,
    organization_id uuid NOT NULL REFERENCES organizations (id),
    priority varchar(10) NOT NULL,
    response_minutes integer NOT NULL,
    resolution_minutes integer NOT NULL,
    updated_at timestamptz NOT NULL,
    updated_by uuid REFERENCES users (id),
    version bigint NOT NULL,
    CONSTRAINT uq_sla_policies_org_priority UNIQUE (organization_id, priority),
    CONSTRAINT ck_sla_policies_priority
        CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT ck_sla_policies_response_positive CHECK (response_minutes > 0),
    CONSTRAINT ck_sla_policies_resolution_valid
        CHECK (resolution_minutes > 0 AND resolution_minutes >= response_minutes)
);

CREATE TABLE audit_logs (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    organization_id uuid REFERENCES organizations (id),
    actor_id uuid,
    actor_email varchar(160),
    action varchar(60) NOT NULL,
    entity_type varchar(60) NOT NULL,
    entity_id varchar(64),
    summary varchar(255),
    before_state jsonb,
    after_state jsonb,
    ip_address varchar(45),
    user_agent varchar(300),
    correlation_id varchar(64),
    occurred_at timestamptz NOT NULL
);

CREATE INDEX idx_audit_logs_org_occurred ON audit_logs (organization_id, occurred_at DESC);
CREATE INDEX idx_audit_logs_org_entity ON audit_logs (organization_id, entity_type, entity_id);
CREATE INDEX idx_audit_logs_org_action ON audit_logs (organization_id, action);
