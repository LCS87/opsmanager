import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, Routes, provideRouter } from '@angular/router';
import { signIn } from '../../../testing/auth-testing';
import { NotificationService } from '../notifications/notification.service';
import { authGuard, guestGuard } from './auth.guard';
import { AuthService } from './auth.service';
import { roleGuard } from './role.guard';

@Component({ template: '' })
class DummyPage {}

const routes: Routes = [
  { path: 'login', component: DummyPage, canActivate: [guestGuard] },
  { path: 'register', component: DummyPage, canActivate: [guestGuard] },
  { path: 'app', component: DummyPage, canActivate: [authGuard] },
  {
    path: 'admin',
    component: DummyPage,
    canActivate: [authGuard, roleGuard],
    data: { roles: ['ORG_ADMIN', 'AUDITOR'] },
  },
];

describe('guards de rota', () => {
  let router: Router;
  let auth: AuthService;
  let http: HttpTestingController;
  let notifications: NotificationService;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    });
    router = TestBed.inject(Router);
    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
    notifications = TestBed.inject(NotificationService);
  });

  afterEach(() => {
    http.verify();
    localStorage.clear();
  });

  it('authGuard redireciona usuário anônimo para /login com returnUrl', async () => {
    const navigated = await router.navigateByUrl('/app');

    // Redirecionamentos via UrlTree resolvem a navegação com sucesso para a rota de destino.
    expect(navigated).toBe(true);
    const tree = router.parseUrl(router.url);
    expect(tree.root.children['primary']?.segments[0]?.path).toBe('login');
    expect(tree.queryParamMap.get('returnUrl')).toBe('/app');
  });

  it('authGuard libera usuário autenticado', async () => {
    signIn(http, auth);

    const navigated = await router.navigateByUrl('/app');

    expect(navigated).toBe(true);
    expect(router.url).toBe('/app');
  });

  it('guestGuard permite login/registro para anônimos e redireciona autenticados', async () => {
    expect(await router.navigateByUrl('/login')).toBe(true);
    expect(router.url).toBe('/login');

    signIn(http, auth);
    await router.navigateByUrl('/register');
    expect(router.url).toBe('/app');

    await router.navigateByUrl('/login');
    expect(router.url).toBe('/app');
  });

  it('guestGuard respeita returnUrl seguro e ignora destinos externos', async () => {
    signIn(http, auth);

    await router.navigateByUrl('/login?returnUrl=%2Fadmin');
    expect(router.url).toBe('/admin');

    await router.navigateByUrl('/login?returnUrl=https%3A%2F%2Fevil.example');
    expect(router.url).toBe('/app');
  });

  it('roleGuard bloqueia papel sem permissão, notifica e volta ao painel', async () => {
    signIn(http, auth, { role: 'AGENT' });
    await router.navigateByUrl('/app');

    const navigated = await router.navigateByUrl('/admin');

    expect(navigated).toBe(false);
    expect(router.url).toBe('/app');
    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Você não tem permissão para acessar esta página.',
    );
  });

  it('roleGuard libera papéis listados em route.data.roles', async () => {
    signIn(http, auth, { role: 'AUDITOR' });

    const navigated = await router.navigateByUrl('/admin');

    expect(navigated).toBe(true);
    expect(router.url).toBe('/admin');
  });

  it('roleGuard sem sessão redireciona para o login', async () => {
    // authGuard roda antes e já redireciona; garantimos o comportamento mesmo se isolado.
    await router.navigateByUrl('/admin');

    expect(router.url).toContain('/login');
  });
});
