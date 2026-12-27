import { InvitationStatus, MembershipStatus, Priority, Role } from '../models/api.models';

/** Capacidades de UI derivadas do papel (espelha a matriz RBAC de docs/05, seção 3). */
export interface Capabilities {
  manageOrganization: boolean;
  manageSla: boolean;
  viewMembers: boolean;
  manageMembers: boolean;
  manageInvitations: boolean;
  createDepartment: boolean;
  manageDepartments: boolean;
  viewAudit: boolean;
}

export const ALL_ROLES: readonly Role[] = ['ORG_ADMIN', 'MANAGER', 'AGENT', 'REQUESTER', 'AUDITOR'];

/** Papéis que podem ser atribuídos em convites (ORG_ADMIN é promovido por um admin). */
export const INVITABLE_ROLES: readonly Exclude<Role, 'ORG_ADMIN'>[] = [
  'MANAGER',
  'AGENT',
  'REQUESTER',
  'AUDITOR',
];

export const ROLE_LABELS: Record<Role, string> = {
  ORG_ADMIN: 'Administrador',
  MANAGER: 'Gerente',
  AGENT: 'Agente',
  REQUESTER: 'Solicitante',
  AUDITOR: 'Auditor',
};

export const MEMBERSHIP_STATUS_LABELS: Record<MembershipStatus, string> = {
  ACTIVE: 'Ativo',
  DISABLED: 'Desativado',
};

export const INVITATION_STATUS_LABELS: Record<InvitationStatus, string> = {
  PENDING: 'Pendente',
  ACCEPTED: 'Aceito',
  EXPIRED: 'Expirado',
  REVOKED: 'Revogado',
};

export const PRIORITY_LABELS: Record<Priority, string> = {
  CRITICAL: 'Crítica',
  HIGH: 'Alta',
  MEDIUM: 'Média',
  LOW: 'Baixa',
};

export const PRIORITY_ORDER: readonly Priority[] = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'];

const NO_CAPABILITIES: Capabilities = {
  manageOrganization: false,
  manageSla: false,
  viewMembers: false,
  manageMembers: false,
  manageInvitations: false,
  createDepartment: false,
  manageDepartments: false,
  viewAudit: false,
};

export const ROLE_CAPABILITIES: Record<Role, Capabilities> = {
  ORG_ADMIN: {
    manageOrganization: true,
    manageSla: true,
    viewMembers: true,
    manageMembers: true,
    manageInvitations: true,
    createDepartment: true,
    manageDepartments: true,
    viewAudit: true,
  },
  MANAGER: {
    manageOrganization: false,
    manageSla: true,
    viewMembers: true,
    manageMembers: false,
    manageInvitations: false,
    createDepartment: true,
    manageDepartments: false,
    viewAudit: false,
  },
  AGENT: { ...NO_CAPABILITIES },
  REQUESTER: { ...NO_CAPABILITIES },
  AUDITOR: {
    ...NO_CAPABILITIES,
    viewMembers: true,
    viewAudit: true,
  },
};

export function capabilitiesFor(role: Role | null | undefined): Capabilities {
  return role ? ROLE_CAPABILITIES[role] : NO_CAPABILITIES;
}

/** Papéis autorizados a acessar cada rota administrativa (usado pelo roleGuard). */
export const ROUTE_ROLES = {
  members: ['ORG_ADMIN', 'MANAGER', 'AUDITOR'] as readonly Role[],
  invitations: ['ORG_ADMIN'] as readonly Role[],
  audit: ['ORG_ADMIN', 'AUDITOR'] as readonly Role[],
};
