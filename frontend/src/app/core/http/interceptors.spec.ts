import {
  HttpClient,
  HttpErrorResponse,
  provideHttpClient,
  withInterceptors,
} from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { NavigationEnd, Router, provideRouter } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { filter } from 'rxjs/operators';
import { signIn } from '../../../testing/auth-testing';
import { AuthService } from '../auth/auth.service';
import { TokenStorage } from '../auth/token-storage';
import { NotificationService } from '../notifications/notification.service';
import { authInterceptor } from './auth.interceptor';
import { errorInterceptor } from './error.interceptor';
import { silentAuthContext, silentAuthenticatedContext } from './http-context';
import { SessionExpiredError } from './session-expired.error';

@Component({ template: '' })
class DummyPage {}

const PROBLEM_UNAUTHENTICATED = {
  title: 'Não autenticado',
  status: 401,
  detail: 'Token ausente, inválido ou expirado.',
  code: 'UNAUTHENTICATED',
};

describe('authInterceptor + errorInterceptor', () => {
  let http: HttpTestingController;
  let client: HttpClient;
  let auth: AuthService;
  let storage: TokenStorage;
  let router: Router;
  let notifications: NotificationService;

  beforeEach(async () => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'login', component: DummyPage },
          { path: 'app', component: DummyPage },
        ]),
        provideHttpClient(withInterceptors([errorInterceptor, authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    client = TestBed.inject(HttpClient);
    auth = TestBed.inject(AuthService);
    storage = TestBed.inject(TokenStorage);
    router = TestBed.inject(Router);
    notifications = TestBed.inject(NotificationService);
    await router.navigateByUrl('/app');
  });

  afterEach(() => {
    http.verify();
    localStorage.clear();
  });

  it('anexa o access token às requisições autenticadas da API', () => {
    signIn(http, auth);
    let body: unknown;
    client.get('/api/v1/members').subscribe((res) => (body = res));

    const req = http.expectOne('/api/v1/members');
    expect(req.request.headers.get('Authorization')).toBe('Bearer access-token-1');
    req.flush({ content: [] });
    expect(body).toEqual({ content: [] });
    expect(notifications.notifications()).toEqual([]);
  });

  it('não anexa Bearer em rotas públicas, requisições sem API e com SKIP_AUTH', () => {
    signIn(http, auth);

    client.post('/api/v1/auth/refresh', {}, { context: silentAuthContext() }).subscribe();
    const refresh = http.expectOne('/api/v1/auth/refresh');
    expect(refresh.request.headers.has('Authorization')).toBe(false);
    refresh.flush({});

    client.post('/api/v1/invitations/abc123/accept', {}).subscribe();
    const accept = http.expectOne('/api/v1/invitations/abc123/accept');
    expect(accept.request.headers.has('Authorization')).toBe(false);
    accept.flush({});

    client.get('/actuator/health').subscribe({ error: () => undefined });
    const health = http.expectOne('/actuator/health');
    expect(health.request.headers.has('Authorization')).toBe(false);
    health.flush({ status: 'DOWN' }, { status: 503, statusText: 'Service Unavailable' });
    // Fora da API, o errorInterceptor não dispara toast.
    expect(notifications.notifications()).toEqual([]);
  });

  it('em 401 renova o token e repete a requisição uma única vez com o novo Bearer', () => {
    signIn(http, auth);
    let result: unknown;
    client.get('/api/v1/members').subscribe((res) => (result = res));

    const first = http.expectOne('/api/v1/members');
    expect(first.request.headers.get('Authorization')).toBe('Bearer access-token-1');
    first.flush(PROBLEM_UNAUTHENTICATED, { status: 401, statusText: 'Unauthorized' });

    const refresh = http.expectOne('/api/v1/auth/refresh');
    expect(refresh.request.body).toEqual({ refreshToken: 'refresh-token-1' });
    expect(refresh.request.headers.has('Authorization')).toBe(false);
    refresh.flush({
      accessToken: 'access-token-2',
      refreshToken: 'refresh-token-2',
      expiresIn: 900,
    });

    const retry = http.expectOne('/api/v1/members');
    expect(retry.request.headers.get('Authorization')).toBe('Bearer access-token-2');
    retry.flush({ content: [{ id: 'm1' }] });

    expect(result).toEqual({ content: [{ id: 'm1' }] });
    expect(auth.isAuthenticated()).toBe(true);
    expect(storage.getRefreshToken()).toBe('refresh-token-2');
    expect(notifications.notifications()).toEqual([]);
  });

  it('requisições concorrentes com 401 compartilham um único refresh', () => {
    signIn(http, auth);
    const results: unknown[] = [];
    client.get('/api/v1/members').subscribe((res) => results.push(res));
    client.get('/api/v1/departments').subscribe((res) => results.push(res));

    const members = http.expectOne('/api/v1/members');
    const departments = http.expectOne('/api/v1/departments');
    members.flush(PROBLEM_UNAUTHENTICATED, { status: 401, statusText: 'Unauthorized' });
    departments.flush(PROBLEM_UNAUTHENTICATED, { status: 401, statusText: 'Unauthorized' });

    // Apenas uma chamada de refresh, mesmo com dois 401 simultâneos.
    const refresh = http.expectOne('/api/v1/auth/refresh');
    refresh.flush({
      accessToken: 'access-token-2',
      refreshToken: 'refresh-token-2',
      expiresIn: 900,
    });

    const retryMembers = http.expectOne('/api/v1/members');
    const retryDepartments = http.expectOne('/api/v1/departments');
    expect(retryMembers.request.headers.get('Authorization')).toBe('Bearer access-token-2');
    expect(retryDepartments.request.headers.get('Authorization')).toBe('Bearer access-token-2');
    retryMembers.flush({ content: ['m'] });
    retryDepartments.flush([]);

    expect(results).toHaveLength(2);
    http.expectNone('/api/v1/auth/refresh');
  });

  it('quando o refresh falha, encerra a sessão, redireciona ao login e notifica uma vez', async () => {
    signIn(http, auth);
    let receivedError: unknown;
    let receivedNext = false;
    client.get('/api/v1/members').subscribe({
      next: () => (receivedNext = true),
      error: (err) => (receivedError = err),
    });

    http
      .expectOne('/api/v1/members')
      .flush(PROBLEM_UNAUTHENTICATED, { status: 401, statusText: 'Unauthorized' });
    const navigation = firstValueFrom(
      router.events.pipe(filter((event): event is NavigationEnd => event instanceof NavigationEnd)),
    );
    http
      .expectOne('/api/v1/auth/refresh')
      .flush(
        { detail: 'Refresh token reutilizado. Sessão revogada.', code: 'UNAUTHENTICATED' },
        { status: 401, statusText: 'Unauthorized' },
      );

    await navigation;

    expect(receivedNext).toBe(false);
    expect(receivedError).toBeInstanceOf(SessionExpiredError);
    expect(auth.isAuthenticated()).toBe(false);
    expect(storage.getRefreshToken()).toBeNull();
    expect(storage.getAccessToken()).toBeNull();
    http.expectNone('/api/v1/members');

    const tree = router.parseUrl(router.url);
    expect(tree.root.children['primary']?.segments[0]?.path).toBe('login');
    expect(tree.queryParamMap.get('sessionExpired')).toBe('1');
    expect(tree.queryParamMap.get('returnUrl')).toBe('/app');

    const toasts = notifications.notifications();
    expect(toasts).toHaveLength(1);
    expect(toasts[0].kind).toBe('error');
    expect(toasts[0].message).toBe('Sua sessão expirou. Entre novamente.');
  });

  it('não tenta renovar em 401 de endpoints /auth/ nem sem refresh token', () => {
    signIn(http, auth);
    let switchError: unknown;
    client.post('/api/v1/auth/switch-organization', { organizationId: 'x' }).subscribe({
      error: (err) => (switchError = err),
    });
    http
      .expectOne('/api/v1/auth/switch-organization')
      .flush(
        { detail: 'Sessão inválida.', code: 'UNAUTHENTICATED' },
        { status: 401, statusText: 'Unauthorized' },
      );
    expect(switchError).toBeInstanceOf(HttpErrorResponse);
    http.expectNone('/api/v1/auth/refresh');
    expect(notifications.notifications().map((n) => n.message)).toContain('Sessão inválida.');

    notifications.clear();
    auth.clearSession();

    client.get('/api/v1/members').subscribe({ error: () => undefined });
    const unauthenticated = http.expectOne('/api/v1/members');
    expect(unauthenticated.request.headers.has('Authorization')).toBe(false);
    unauthenticated.flush(
      { detail: 'Autenticação necessária.', code: 'UNAUTHENTICATED' },
      { status: 401, statusText: 'Unauthorized' },
    );
    http.expectNone('/api/v1/auth/refresh');
    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Autenticação necessária.',
    );
  });

  it('exibe toast com o detail do ProblemDetail em erros de negócio', () => {
    signIn(http, auth);
    let status = 0;
    client.get('/api/v1/departments').subscribe({
      error: (err: HttpErrorResponse) => (status = err.status),
    });

    http.expectOne('/api/v1/departments').flush(
      {
        detail: 'Departamento informado não existe ou está inativo.',
        code: 'UNPROCESSABLE_ENTITY',
      },
      { status: 422, statusText: 'Unprocessable Entity' },
    );

    expect(status).toBe(422);
    const toasts = notifications.notifications();
    expect(toasts).toHaveLength(1);
    expect(toasts[0]).toMatchObject({
      kind: 'error',
      message: 'Departamento informado não existe ou está inativo.',
    });
  });

  it('não exibe toast quando o contexto pede tratamento silencioso', () => {
    signIn(http, auth);
    let status = 0;
    client
      .get('/api/v1/users/me', { context: silentAuthenticatedContext() })
      .subscribe({ error: (err: HttpErrorResponse) => (status = err.status) });

    http
      .expectOne('/api/v1/users/me')
      .flush({ detail: 'Erro interno.' }, { status: 500, statusText: 'Server Error' });

    expect(status).toBe(500);
    expect(notifications.notifications()).toEqual([]);
  });

  it('exibe mensagem de conexão para falha de rede (status 0)', () => {
    signIn(http, auth);
    client.get('/api/v1/members').subscribe({ error: () => undefined });

    http
      .expectOne('/api/v1/members')
      .flush(new ProgressEvent('error'), { status: 0, statusText: 'Unknown Error' });

    expect(notifications.notifications()[0].message).toContain(
      'Não foi possível conectar ao servidor',
    );
  });
});
