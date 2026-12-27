/** Tipos compartilhados da API (alinhados a docs/04-api.md e aos DTOs do backend). */

export type Role = 'ORG_ADMIN' | 'MANAGER' | 'AGENT' | 'REQUESTER' | 'AUDITOR';
export type MembershipStatus = 'ACTIVE' | 'DISABLED';
export type InvitationStatus = 'PENDING' | 'ACCEPTED' | 'EXPIRED' | 'REVOKED';
export type Priority = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export interface FieldViolation {
  field: string;
  message: string;
}

/** Corpo de erro RFC 9457 retornado pelo backend. */
export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  code?: string;
  traceId?: string;
  errors?: FieldViolation[];
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface UserSummary {
  id: string;
  name: string;
  email: string;
}

export interface OrganizationSummary {
  id: string;
  name: string;
  slug?: string;
  role: Role;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  expiresIn: number;
  user: UserSummary;
  activeOrganization: OrganizationSummary;
  organizations: OrganizationSummary[];
}

export interface RefreshResponse {
  accessToken: string;
  refreshToken: string;
  expiresIn: number;
}

export interface MeResponse {
  user: UserSummary;
  activeOrganization: OrganizationSummary;
  organizations: OrganizationSummary[];
}

export interface LoginPayload {
  email: string;
  password: string;
}

export interface RegisterPayload {
  organizationName: string;
  document?: string | null;
  adminName: string;
  adminEmail: string;
  password: string;
}

export interface AcceptInvitationPayload {
  name?: string | null;
  password?: string | null;
}

export interface InvitationAccepted {
  organizationId: string;
  organizationName: string;
  email: string;
  role: Role;
}

export interface UserProfile {
  id: string;
  name: string;
  email: string;
  status: string;
  lastLoginAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface Organization {
  id: string;
  name: string;
  slug: string;
  document: string | null;
  timezone: string;
  status: string;
  createdAt: string;
  updatedAt: string;
}

export interface UpdateOrganizationPayload {
  name?: string;
  document?: string;
  timezone?: string;
}

export interface SlaPolicy {
  priority: Priority;
  responseMinutes: number;
  resolutionMinutes: number;
  updatedAt: string;
  updatedBy: string | null;
}

export interface UpdateSlaPolicyPayload {
  responseMinutes: number;
  resolutionMinutes: number;
}

export interface Department {
  id: string;
  name: string;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface DepartmentFilter {
  active?: boolean | null;
  q?: string | null;
}

export interface UpdateDepartmentPayload {
  name?: string;
  active?: boolean;
}

export interface Member {
  id: string;
  userId: string;
  name: string;
  email: string;
  role: Role;
  status: MembershipStatus;
  departmentId: string | null;
  departmentName: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface MemberQuery {
  role?: Role | null;
  status?: MembershipStatus | null;
  departmentId?: string | null;
  q?: string | null;
  page?: number;
  size?: number;
}

export interface UpdateMemberPayload {
  role?: Role;
  departmentId?: string | null;
  status?: MembershipStatus;
}

export interface Invitation {
  id: string;
  email: string;
  role: Role;
  departmentId: string | null;
  departmentName: string | null;
  status: InvitationStatus;
  invitedBy?: string;
  expiresAt: string;
  acceptedAt?: string | null;
  revokedAt?: string | null;
  createdAt: string;
}

export interface InvitationCreated extends Invitation {
  token: string;
}

export interface CreateInvitationPayload {
  email: string;
  role: Exclude<Role, 'ORG_ADMIN'>;
  departmentId?: string | null;
}

export interface AuditLogSummary {
  id: number;
  actorId: string | null;
  actorEmail: string | null;
  action: string;
  entityType: string;
  entityId: string | null;
  summary: string | null;
  occurredAt: string;
}

export interface AuditLogDetail extends AuditLogSummary {
  organizationId: string;
  beforeState: Record<string, unknown> | null;
  afterState: Record<string, unknown> | null;
  ipAddress: string | null;
  userAgent: string | null;
  correlationId: string | null;
}

export interface AuditLogQuery {
  actorId?: string | null;
  action?: string | null;
  entityType?: string | null;
  entityId?: string | null;
  from?: string | null;
  to?: string | null;
  page?: number;
  size?: number;
}

export interface Asset {
  id: string;
  code: string;
  name: string;
  type: string;
  criticality: Priority;
  status: string;
  serialNumber?: string | null;
  location?: string | null;
  acquiredOn?: string | null;
  warrantyUntil?: string | null;
  notes?: string | null;
  organizationId: string;
  departmentId?: string | null;
  custodianId?: string | null;
  createdBy?: string | null;
  updatedAt: string;
  version: number;
}

/** Indicadores de dashboard para cards (pendências, SLA, MTFR, MTTR, etc.). */
export interface DashboardIndicator {
  id: string;
  label: string;
  value: string;
  subtitle: string;
  criticality: string;
  trend: string;
  isPositive: boolean;
}

/** Item resumido da lista de ordens de serviço (usado em tabelas e cards). */
export interface ServiceOrderListItem {
  id: string;
  orderNumber: string;
  title: string;
  status: OrderStatus;
  origin: string;
  priority: string;
  criticality: string;
  requesterName: string;
  assigneeName: string | null;
  createdAt: string;
}

type OrderStatus = 'OPEN' | 'IN_PROGRESS' | 'WAITING' | 'RESOLVED' | 'CLOSED' | 'CANCELED';
type UUID = string;
type Priority = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
