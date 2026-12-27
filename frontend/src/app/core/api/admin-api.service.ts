import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AuditLogDetail,
  AuditLogQuery,
  AuditLogSummary,
  CreateInvitationPayload,
  Department,
  DepartmentFilter,
  Invitation,
  InvitationCreated,
  InvitationStatus,
  Member,
  MemberQuery,
  Organization,
  PageResponse,
  Priority,
  SlaPolicy,
  UpdateDepartmentPayload,
  UpdateMemberPayload,
  UpdateOrganizationPayload,
  UpdateSlaPolicyPayload,
} from '../models/api.models';

type ParamValue = string | number | boolean | null | undefined;

function buildParams(values: Record<string, ParamValue>): HttpParams {
  let params = new HttpParams();
  for (const [key, value] of Object.entries(values)) {
    if (value === null || value === undefined) {
      continue;
    }
    const text = String(value).trim();
    if (text.length === 0) {
      continue;
    }
    params = params.set(key, text);
  }
  return params;
}

/** Cliente HTTP das telas administrativas do M1 (organização, SLA, departamentos, membros, convites e auditoria). */
@Injectable({ providedIn: 'root' })
export class AdminApiService {
  private readonly http = inject(HttpClient);
  private readonly api = '/api/v1';

  // --- Organização e SLA ---

  getOrganization(): Observable<Organization> {
    return this.http.get<Organization>(`${this.api}/organization`);
  }

  updateOrganization(payload: UpdateOrganizationPayload): Observable<Organization> {
    return this.http.patch<Organization>(`${this.api}/organization`, payload);
  }

  listSlaPolicies(): Observable<SlaPolicy[]> {
    return this.http.get<SlaPolicy[]>(`${this.api}/organization/sla-policies`);
  }

  updateSlaPolicy(priority: Priority, payload: UpdateSlaPolicyPayload): Observable<SlaPolicy> {
    return this.http.put<SlaPolicy>(`${this.api}/organization/sla-policies/${priority}`, payload);
  }

  // --- Departamentos ---

  listDepartments(filter: DepartmentFilter = {}): Observable<Department[]> {
    const params = buildParams({
      active: filter.active ?? undefined,
      q: filter.q,
    });
    return this.http.get<Department[]>(`${this.api}/departments`, { params });
  }

  createDepartment(name: string): Observable<Department> {
    return this.http.post<Department>(`${this.api}/departments`, { name: name.trim() });
  }

  updateDepartment(id: string, payload: UpdateDepartmentPayload): Observable<Department> {
    return this.http.patch<Department>(`${this.api}/departments/${id}`, payload);
  }

  deleteDepartment(id: string): Observable<void> {
    return this.http.delete<void>(`${this.api}/departments/${id}`);
  }

  // --- Membros ---

  listMembers(query: MemberQuery = {}): Observable<PageResponse<Member>> {
    const params = buildParams({
      role: query.role,
      status: query.status,
      departmentId: query.departmentId,
      q: query.q,
      page: query.page ?? 0,
      size: query.size ?? 20,
    });
    return this.http.get<PageResponse<Member>>(`${this.api}/members`, { params });
  }

  updateMember(id: string, payload: UpdateMemberPayload): Observable<Member> {
    return this.http.patch<Member>(`${this.api}/members/${id}`, payload);
  }

  // --- Convites ---

  listInvitations(status?: InvitationStatus | ''): Observable<Invitation[]> {
    const params = buildParams({ status });
    return this.http.get<Invitation[]>(`${this.api}/invitations`, { params });
  }

  createInvitation(payload: CreateInvitationPayload): Observable<InvitationCreated> {
    return this.http.post<InvitationCreated>(`${this.api}/invitations`, {
      email: payload.email.trim(),
      role: payload.role,
      departmentId: payload.departmentId ?? null,
    });
  }

  revokeInvitation(id: string): Observable<void> {
    return this.http.delete<void>(`${this.api}/invitations/${id}`);
  }

  // --- Auditoria ---

  listAuditLogs(query: AuditLogQuery = {}): Observable<PageResponse<AuditLogSummary>> {
    const params = buildParams({
      actorId: query.actorId,
      action: query.action,
      entityType: query.entityType,
      entityId: query.entityId,
      from: query.from,
      to: query.to,
      page: query.page ?? 0,
      size: query.size ?? 20,
    });
    return this.http.get<PageResponse<AuditLogSummary>>(`${this.api}/audit-logs`, { params });
  }

  getAuditLog(id: number): Observable<AuditLogDetail> {
    return this.http.get<AuditLogDetail>(`${this.api}/audit-logs/${id}`);
  }

  // --- Ativos ---

  interface AssetListParams {
    status?: string;
    q?: string;
  }

  listAssets(params: AssetListParams = {}): Observable<PageResponse<Asset>> {
    const httpParams = buildParams({
      status: params.status,
      q: params.q,
    });
    return this.http.get<PageResponse<Asset>>(`${this.api}/assets`, { params: httpParams });
  }
}
