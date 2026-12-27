import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import {
  Observable,
  catchError,
  finalize,
  map,
  of,
  shareReplay,
  switchMap,
  tap,
  throwError,
} from 'rxjs';
import {
  AcceptInvitationPayload,
  AuthResponse,
  InvitationAccepted,
  MeResponse,
  OrganizationSummary,
  RefreshResponse,
  RegisterPayload,
  Role,
  UserSummary,
} from '../models/api.models';
import { silentAuthenticatedContext, silentAuthContext } from '../http/http-context';
import { SessionExpiredError } from '../http/session-expired.error';
import { Capabilities, capabilitiesFor } from './permissions';
import { TokenStorage } from './token-storage';

const API = '/api/v1';

/** Estado de autenticação baseado em signals: usuário, organização ativa, papéis e tokens. */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly storage = inject(TokenStorage);

  private readonly _user = signal<UserSummary | null>(null);
  private readonly _activeOrganization = signal<OrganizationSummary | null>(null);
  private readonly _organizations = signal<OrganizationSummary[]>([]);
  private readonly _accessToken = signal<string | null>(null);

  private refreshInFlight: Observable<string> | null = null;

  readonly user = this._user.asReadonly();
  readonly activeOrganization = this._activeOrganization.asReadonly();
  readonly organizations = this._organizations.asReadonly();
  readonly accessToken = this._accessToken.asReadonly();

  readonly isAuthenticated = computed(
    () => this._user() !== null && this._activeOrganization() !== null,
  );

  readonly role = computed<Role | null>(() => this._activeOrganization()?.role ?? null);

  readonly capabilities = computed<Capabilities>(() => capabilitiesFor(this.role()));

  login(email: string, password: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(
        `${API}/auth/login`,
        { email: email.trim(), password },
        { context: silentAuthContext() },
      )
      .pipe(tap((response) => this.applySession(response)));
  }

  register(payload: RegisterPayload): Observable<AuthResponse> {
    const body = {
      organizationName: payload.organizationName.trim(),
      document: payload.document?.trim() ? payload.document.trim() : null,
      adminName: payload.adminName.trim(),
      adminEmail: payload.adminEmail.trim(),
      password: payload.password,
    };
    return this.http
      .post<AuthResponse>(`${API}/auth/register`, body, { context: silentAuthContext() })
      .pipe(tap((response) => this.applySession(response)));
  }

  acceptInvitation(
    token: string,
    payload: AcceptInvitationPayload,
  ): Observable<InvitationAccepted> {
    const body = {
      name: payload.name?.trim() || null,
      password: payload.password || null,
    };
    return this.http.post<InvitationAccepted>(
      `${API}/invitations/${encodeURIComponent(token)}/accept`,
      body,
      { context: silentAuthContext() },
    );
  }

  /** Restaura a sessão no boot da aplicação: renova o access token e recarrega /auth/me. */
  restoreSession(): Observable<boolean> {
    if (!this.storage.getRefreshToken()) {
      return of(false);
    }
    return this.refreshAccessToken().pipe(
      switchMap(() => this.loadMe()),
      map(() => true),
      catchError(() => {
        this.clearSession();
        return of(false);
      }),
    );
  }

  /**
   * Renova o access token com o refresh token atual. Chamadas concorrentes compartilham a mesma
   * requisição (single-flight), evitando disparar reuso de token por engano.
   */
  refreshAccessToken(): Observable<string> {
    const refreshToken = this.storage.getRefreshToken();
    if (!refreshToken) {
      return throwError(() => new SessionExpiredError());
    }
    if (!this.refreshInFlight) {
      this.refreshInFlight = this.http
        .post<RefreshResponse>(
          `${API}/auth/refresh`,
          { refreshToken },
          { context: silentAuthContext() },
        )
        .pipe(
          tap((response) => this.applyTokens(response)),
          map((response) => response.accessToken),
          finalize(() => {
            this.refreshInFlight = null;
          }),
          shareReplay({ bufferSize: 1, refCount: false }),
        );
    }
    return this.refreshInFlight;
  }

  logout(): Observable<void> {
    const refreshToken = this.storage.getRefreshToken();
    if (!refreshToken) {
      this.clearSession();
      return of(undefined);
    }
    return this.http
      .post<void>(`${API}/auth/logout`, { refreshToken }, { context: silentAuthenticatedContext() })
      .pipe(
        catchError(() => of(undefined)),
        finalize(() => this.clearSession()),
      );
  }

  switchOrganization(organizationId: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${API}/auth/switch-organization`, { organizationId })
      .pipe(tap((response) => this.applySession(response)));
  }

  loadMe(): Observable<MeResponse> {
    return this.http
      .get<MeResponse>(`${API}/auth/me`, { context: silentAuthenticatedContext() })
      .pipe(tap((me) => this.applyMe(me)));
  }

  clearSession(): void {
    this.storage.clear();
    this._accessToken.set(null);
    this._user.set(null);
    this._activeOrganization.set(null);
    this._organizations.set([]);
  }

  refreshTokenPresent(): boolean {
    return this.storage.getRefreshToken() !== null;
  }

  hasAnyRole(roles: readonly Role[] | undefined | null): boolean {
    const current = this.role();
    if (!current) {
      return false;
    }
    return !roles || roles.length === 0 || roles.includes(current);
  }

  updateUserName(name: string): void {
    const current = this._user();
    if (current) {
      this._user.set({ ...current, name });
    }
  }

  renameOrganization(organizationId: string, name: string): void {
    this._organizations.update((list) =>
      list.map((org) => (org.id === organizationId ? { ...org, name } : org)),
    );
    const active = this._activeOrganization();
    if (active && active.id === organizationId) {
      this._activeOrganization.set({ ...active, name });
    }
  }

  private applySession(response: AuthResponse): void {
    this.applyTokens(response);
    this._user.set(response.user);
    this._activeOrganization.set(response.activeOrganization);
    this._organizations.set(response.organizations);
  }

  private applyTokens(response: RefreshResponse): void {
    this.storage.setAccessToken(response.accessToken);
    this.storage.setRefreshToken(response.refreshToken);
    this._accessToken.set(response.accessToken);
  }

  private applyMe(me: MeResponse): void {
    this._user.set(me.user);
    this._activeOrganization.set(me.activeOrganization);
    this._organizations.set(me.organizations);
  }
}
