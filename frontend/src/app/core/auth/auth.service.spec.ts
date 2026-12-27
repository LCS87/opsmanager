import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthResponse, MeResponse, OrganizationSummary } from '../models/api.models';
import { AuthService } from './auth.service';
import { TokenStorage } from './token-storage';
import { SKIP_AUTH } from '../http/http-context';
import { SessionExpiredError } from '../http/session-expired.error';

const USER = {
  id: '11111111-1111-1111-1111-111111111111',
  name: 'Ana Souza',
  email: 'ana@example.com',
};

const ORG_ADMIN: OrganizationSummary = {
  id: '22222222-2222-2222-2222-222222222222',
  name: 'Ação & Cia.',
  slug: 'acao-cia',
  role: 'ORG_ADMIN',
};

const ORG_MANAGER: OrganizationSummary = {
  id: '33333333-3333-3333-3333-333333333333',
  name: 'Segunda Org',
  slug: 'segunda-org',
  role: 'MANAGER',
};

const AUTH_RESPONSE: AuthResponse = {
  accessToken: 'access-1',
  refreshToken: 'refresh-1',
  expiresIn: 900,
  user: USER,
  activeOrganization: ORG_ADMIN,
  organizations: [ORG_ADMIN],
};

describe('AuthService', () => {
  let service: AuthService;
  let http: HttpTestingController;
  let storage: TokenStorage;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
    storage = TestBed.inject(TokenStorage);
  });

  afterEach(() => {
    http.verify();
    localStorage.clear();
  });

  it('login aplica a sessão, persiste tokens e expõe papel/capacidades', () => {
    let result: AuthResponse | undefined;
    service.login('  ana@example.com ', 'Password#1').subscribe((res) => (result = res));

    const req = http.expectOne('/api/v1/auth/login');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ email: 'ana@example.com', password: 'Password#1' });
    expect(req.request.context.get(SKIP_AUTH)).toBe(true);
    req.flush(AUTH_RESPONSE);

    expect(result).toEqual(AUTH_RESPONSE);
    expect(service.isAuthenticated()).toBe(true);
    expect(service.user()).toEqual(USER);
    expect(service.activeOrganization()).toEqual(ORG_ADMIN);
    expect(service.organizations()).toEqual([ORG_ADMIN]);
    expect(service.role()).toBe('ORG_ADMIN');
    expect(service.accessToken()).toBe('access-1');
    expect(service.capabilities().manageMembers).toBe(true);
    expect(storage.getAccessToken()).toBe('access-1');
    expect(storage.getRefreshToken()).toBe('refresh-1');
  });

  it('register normaliza o payload e aplica a sessão retornada', () => {
    service
      .register({
        organizationName: '  Ação & Cia. ',
        document: '   ',
        adminName: ' Ana Souza ',
        adminEmail: ' ana@example.com ',
        password: 'Password#1',
      })
      .subscribe();

    const withoutDocument = http.expectOne('/api/v1/auth/register');
    expect(withoutDocument.request.body).toEqual({
      organizationName: 'Ação & Cia.',
      document: null,
      adminName: 'Ana Souza',
      adminEmail: 'ana@example.com',
      password: 'Password#1',
    });
    withoutDocument.flush(AUTH_RESPONSE);
    expect(service.isAuthenticated()).toBe(true);

    service
      .register({
        organizationName: 'Outra',
        document: ' 11.222.333/0001-81 ',
        adminName: 'Bruno',
        adminEmail: 'bruno@example.com',
        password: 'Password#1',
      })
      .subscribe();
    const withDocument = http.expectOne('/api/v1/auth/register');
    expect((withDocument.request.body as Record<string, unknown>)['document']).toBe(
      '11.222.333/0001-81',
    );
    withDocument.flush(AUTH_RESPONSE);
  });

  it('acceptInvitation codifica o token, envia nome/senha e não autentica', () => {
    let accepted: unknown;
    service
      .acceptInvitation('tok/en+1', { name: '  Bruna Lima ', password: 'Password#1' })
      .subscribe((res) => (accepted = res));

    const req = http.expectOne('/api/v1/invitations/tok%2Fen%2B1/accept');
    expect(req.request.body).toEqual({ name: 'Bruna Lima', password: 'Password#1' });
    const response = {
      organizationId: ORG_ADMIN.id,
      organizationName: ORG_ADMIN.name,
      email: 'bruna@example.com',
      role: 'AGENT',
    };
    req.flush(response);

    expect(accepted).toEqual(response);
    expect(service.isAuthenticated()).toBe(false);

    service.acceptInvitation('abc', { name: '', password: null }).subscribe();
    const minimal = http.expectOne('/api/v1/invitations/abc/accept');
    expect(minimal.request.body).toEqual({ name: null, password: null });
    minimal.flush(response);
  });

  it('refreshAccessToken compartilha uma única requisição entre chamadas concorrentes', () => {
    storage.setRefreshToken('refresh-1');
    const received: string[] = [];

    service.refreshAccessToken().subscribe((token) => received.push(token));
    service.refreshAccessToken().subscribe((token) => received.push(token));

    const refresh = http.expectOne('/api/v1/auth/refresh');
    expect(refresh.request.body).toEqual({ refreshToken: 'refresh-1' });
    refresh.flush({ accessToken: 'access-2', refreshToken: 'refresh-2', expiresIn: 900 });

    expect(received).toEqual(['access-2', 'access-2']);
    expect(storage.getAccessToken()).toBe('access-2');
    expect(storage.getRefreshToken()).toBe('refresh-2');
    expect(service.accessToken()).toBe('access-2');

    // Depois de concluído, uma nova chamada dispara nova requisição com o token rotacionado.
    service.refreshAccessToken().subscribe();
    const second = http.expectOne('/api/v1/auth/refresh');
    expect(second.request.body).toEqual({ refreshToken: 'refresh-2' });
    second.flush({ accessToken: 'access-3', refreshToken: 'refresh-3', expiresIn: 900 });
    expect(service.accessToken()).toBe('access-3');
  });

  it('refreshAccessToken sem refresh token emite SessionExpiredError', () => {
    let error: unknown;
    service.refreshAccessToken().subscribe({ error: (err) => (error = err) });

    expect(error).toBeInstanceOf(SessionExpiredError);
    http.expectNone('/api/v1/auth/refresh');
  });

  it('refreshAccessToken propaga a falha e permite nova tentativa depois', () => {
    storage.setRefreshToken('refresh-1');
    let error: unknown;
    service.refreshAccessToken().subscribe({ error: (err) => (error = err) });

    http
      .expectOne('/api/v1/auth/refresh')
      .flush({ detail: 'Refresh token inválido.' }, { status: 401, statusText: 'Unauthorized' });
    expect(error).toBeTruthy();

    service.refreshAccessToken().subscribe();
    const retry = http.expectOne('/api/v1/auth/refresh');
    retry.flush({ accessToken: 'access-2', refreshToken: 'refresh-2', expiresIn: 900 });
    expect(service.accessToken()).toBe('access-2');
  });

  it('restoreSession sem refresh token retorna false sem chamar a API', () => {
    let restored: boolean | undefined;
    service.restoreSession().subscribe((value) => (restored = value));

    expect(restored).toBe(false);
    expect(service.isAuthenticated()).toBe(false);
    http.expectNone(() => true);
  });

  it('restoreSession renova o token e recarrega /auth/me', () => {
    storage.setRefreshToken('refresh-1');
    let restored: boolean | undefined;
    service.restoreSession().subscribe((value) => (restored = value));

    const refresh = http.expectOne('/api/v1/auth/refresh');
    expect(refresh.request.body).toEqual({ refreshToken: 'refresh-1' });
    refresh.flush({ accessToken: 'access-2', refreshToken: 'refresh-2', expiresIn: 900 });

    const me: MeResponse = {
      user: USER,
      activeOrganization: ORG_ADMIN,
      organizations: [ORG_ADMIN, ORG_MANAGER],
    };
    const meReq = http.expectOne('/api/v1/auth/me');
    expect(meReq.request.method).toBe('GET');
    meReq.flush(me);

    expect(restored).toBe(true);
    expect(service.isAuthenticated()).toBe(true);
    expect(service.user()).toEqual(USER);
    expect(service.organizations()).toEqual([ORG_ADMIN, ORG_MANAGER]);
    expect(storage.getRefreshToken()).toBe('refresh-2');
  });

  it('restoreSession limpa a sessão quando a renovação falha', () => {
    storage.setRefreshToken('refresh-expirado');
    storage.setAccessToken('access-antigo');
    let restored: boolean | undefined;
    service.restoreSession().subscribe((value) => (restored = value));

    http
      .expectOne('/api/v1/auth/refresh')
      .flush({ detail: 'Refresh expirado.' }, { status: 401, statusText: 'Unauthorized' });

    expect(restored).toBe(false);
    expect(service.isAuthenticated()).toBe(false);
    expect(storage.getRefreshToken()).toBeNull();
    expect(storage.getAccessToken()).toBeNull();
  });

  it('logout chama a API com o refresh token e encerra a sessão local', () => {
    service.login('ana@example.com', 'Password#1').subscribe();
    http.expectOne('/api/v1/auth/login').flush(AUTH_RESPONSE);
    let completed = false;

    service.logout().subscribe({ complete: () => (completed = true) });

    const req = http.expectOne('/api/v1/auth/logout');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ refreshToken: 'refresh-1' });
    req.flush(null);

    expect(completed).toBe(true);
    expect(service.isAuthenticated()).toBe(false);
    expect(service.accessToken()).toBeNull();
    expect(storage.getRefreshToken()).toBeNull();
  });

  it('logout sem refresh token apenas limpa a sessão local', () => {
    let completed = false;
    service.logout().subscribe({ complete: () => (completed = true) });

    expect(completed).toBe(true);
    expect(service.isAuthenticated()).toBe(false);
    http.expectNone(() => true);
  });

  it('logout limpa a sessão local mesmo quando a API falha', () => {
    service.login('ana@example.com', 'Password#1').subscribe();
    http.expectOne('/api/v1/auth/login').flush(AUTH_RESPONSE);
    let completed = false;

    service.logout().subscribe({ complete: () => (completed = true) });
    http
      .expectOne('/api/v1/auth/logout')
      .flush({ detail: 'indisponível' }, { status: 503, statusText: 'Service Unavailable' });

    expect(completed).toBe(true);
    expect(service.isAuthenticated()).toBe(false);
    expect(storage.getRefreshToken()).toBeNull();
  });

  it('switchOrganization atualiza tokens, organização ativa e papel', () => {
    service.login('ana@example.com', 'Password#1').subscribe();
    http.expectOne('/api/v1/auth/login').flush(AUTH_RESPONSE);

    service.switchOrganization(ORG_MANAGER.id).subscribe();

    const req = http.expectOne('/api/v1/auth/switch-organization');
    expect(req.request.body).toEqual({ organizationId: ORG_MANAGER.id });
    req.flush({
      ...AUTH_RESPONSE,
      accessToken: 'access-org2',
      refreshToken: 'refresh-org2',
      activeOrganization: ORG_MANAGER,
      organizations: [ORG_ADMIN, ORG_MANAGER],
    });

    expect(service.role()).toBe('MANAGER');
    expect(service.activeOrganization()).toEqual(ORG_MANAGER);
    expect(service.organizations()).toEqual([ORG_ADMIN, ORG_MANAGER]);
    expect(service.capabilities().manageMembers).toBe(false);
    expect(service.capabilities().manageSla).toBe(true);
    expect(storage.getAccessToken()).toBe('access-org2');
  });

  it('loadMe atualiza identidade sem alterar tokens', () => {
    storage.setAccessToken('access-1');
    service.loadMe().subscribe();
    http.expectOne('/api/v1/auth/me').flush({
      user: USER,
      activeOrganization: ORG_ADMIN,
      organizations: [ORG_ADMIN],
    } satisfies MeResponse);

    expect(service.isAuthenticated()).toBe(true);
    expect(storage.getAccessToken()).toBe('access-1');
  });

  it('hasAnyRole, updateUserName e renameOrganization refletem nos signals', () => {
    expect(service.hasAnyRole(['ORG_ADMIN'])).toBe(false);

    service.login('ana@example.com', 'Password#1').subscribe();
    http.expectOne('/api/v1/auth/login').flush(AUTH_RESPONSE);

    expect(service.hasAnyRole(['ORG_ADMIN'])).toBe(true);
    expect(service.hasAnyRole(['AGENT', 'ORG_ADMIN'])).toBe(true);
    expect(service.hasAnyRole([])).toBe(true);
    expect(service.hasAnyRole(['AGENT'])).toBe(false);
    expect(service.hasAnyRole(undefined)).toBe(true);

    service.updateUserName('Ana Maria');
    expect(service.user()?.name).toBe('Ana Maria');

    service.renameOrganization(ORG_ADMIN.id, 'Novo Nome');
    expect(service.activeOrganization()?.name).toBe('Novo Nome');
    expect(service.organizations()[0].name).toBe('Novo Nome');

    service.clearSession();
    expect(service.isAuthenticated()).toBe(false);
    expect(service.user()).toBeNull();
    expect(service.organizations()).toEqual([]);
    expect(service.role()).toBeNull();
  });
});
