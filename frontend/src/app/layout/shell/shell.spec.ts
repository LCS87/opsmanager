import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { TEST_ORG, TEST_USER, signIn } from '../../../testing/auth-testing';
import { byTestId, queryByTestId, textOf } from '../../../testing/dom';
import { AuthService } from '../../core/auth/auth.service';
import { OrganizationSummary, Role } from '../../core/models/api.models';
import { NotificationService } from '../../core/notifications/notification.service';
import { Shell } from './shell';

interface ShellInternals {
  logout(): void;
  switchOrganization(organization: OrganizationSummary): void;
  openProfile(): void;
}

function setup(role: Role = 'ORG_ADMIN') {
  TestBed.configureTestingModule({
    imports: [Shell],
    providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
  });
  const auth = TestBed.inject(AuthService);
  const http = TestBed.inject(HttpTestingController);
  const router = TestBed.inject(Router);
  const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
  const navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  signIn(http, auth, { role });
  const fixture = TestBed.createComponent(Shell);
  fixture.detectChanges();
  return {
    fixture,
    root: fixture.nativeElement as HTMLElement,
    component: fixture.componentInstance as unknown as ShellInternals,
    auth,
    http,
    notifications: TestBed.inject(NotificationService),
    navigate,
    navigateByUrl,
  };
}

describe('Shell', () => {
  it('exibe organização ativa, papel, iniciais e todos os itens para ORG_ADMIN', () => {
    const { root } = setup('ORG_ADMIN');

    expect(textOf(root, 'sidenav-org')).toBe('Ação & Cia.');
    expect(textOf(root, 'role-badge')).toBe('Administrador');
    expect(root.textContent).toContain('AS');
    expect(root.textContent).toContain(TEST_USER.name);
    for (const route of [
      '/app',
      '/app/departamentos',
      '/app/configuracoes',
      '/app/sla',
      '/app/membros',
      '/app/convites',
      '/app/auditoria',
      '/app/perfil',
    ]) {
      expect(queryByTestId(root, `nav-${route}`), `item ${route}`).not.toBeNull();
    }
  });

  it('oculta itens administrativos conforme o papel', () => {
    const agent = setup('AGENT');
    expect(queryByTestId(agent.root, 'nav-/app/membros')).toBeNull();
    expect(queryByTestId(agent.root, 'nav-/app/convites')).toBeNull();
    expect(queryByTestId(agent.root, 'nav-/app/auditoria')).toBeNull();
    expect(queryByTestId(agent.root, 'nav-/app/departamentos')).not.toBeNull();
    expect(queryByTestId(agent.root, 'nav-/app/perfil')).not.toBeNull();
    expect(textOf(agent.root, 'role-badge')).toBe('Agente');
    TestBed.resetTestingModule();

    const auditor = setup('AUDITOR');
    expect(queryByTestId(auditor.root, 'nav-/app/membros')).not.toBeNull();
    expect(queryByTestId(auditor.root, 'nav-/app/auditoria')).not.toBeNull();
    expect(queryByTestId(auditor.root, 'nav-/app/convites')).toBeNull();
    expect(textOf(auditor.root, 'role-badge')).toBe('Auditor');
  });

  it('troca de organização ativa, notifica e navega ao painel', () => {
    TestBed.configureTestingModule({
      imports: [Shell],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    const auth = TestBed.inject(AuthService);
    const http = TestBed.inject(HttpTestingController);
    const router = TestBed.inject(Router);
    const navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    const secondOrg: OrganizationSummary = {
      id: '33333333-3333-3333-3333-333333333333',
      name: 'Segunda Org',
      slug: 'segunda-org',
      role: 'MANAGER',
    };
    signIn(http, auth, { organizations: [TEST_ORG, secondOrg] });
    const fixture = TestBed.createComponent(Shell);
    fixture.detectChanges();
    const notifications = TestBed.inject(NotificationService);
    const component = fixture.componentInstance as unknown as ShellInternals;

    component.switchOrganization(secondOrg);

    const req = http.expectOne('/api/v1/auth/switch-organization');
    expect(req.request.body).toEqual({ organizationId: secondOrg.id });
    req.flush({
      accessToken: 'access-2',
      refreshToken: 'refresh-2',
      expiresIn: 900,
      user: TEST_USER,
      activeOrganization: secondOrg,
      organizations: [TEST_ORG, secondOrg],
    });
    fixture.detectChanges();

    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Organização ativa: Segunda Org',
    );
    expect(navigateByUrl).toHaveBeenCalledWith('/app');
    expect(auth.role()).toBe('MANAGER');
    expect(textOf(fixture.nativeElement as HTMLElement, 'role-badge')).toBe('Gerente');
    // MANAGER perde Convites e Auditoria, mas mantém Membros.
    expect(queryByTestId(fixture.nativeElement as HTMLElement, 'nav-/app/convites')).toBeNull();
    expect(queryByTestId(fixture.nativeElement as HTMLElement, 'nav-/app/membros')).not.toBeNull();
  });

  it('não faz nada ao selecionar a organização já ativa', () => {
    const { component, http } = setup();

    component.switchOrganization({ ...TEST_ORG });

    http.expectNone('/api/v1/auth/switch-organization');
  });

  it('logout chama a API, limpa a sessão, notifica e navega para o login', () => {
    const { component, http, auth, notifications, navigate } = setup();

    component.logout();

    const req = http.expectOne('/api/v1/auth/logout');
    expect(req.request.body).toEqual({ refreshToken: 'refresh-token-1' });
    req.flush(null);

    expect(auth.isAuthenticated()).toBe(false);
    expect(notifications.notifications().map((n) => n.message)).toContain('Sessão encerrada.');
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });

  it('abre o perfil pelo menu do usuário', () => {
    const { component, navigate } = setup();

    component.openProfile();

    expect(navigate).toHaveBeenCalledWith(['/app/perfil']);
  });

  it('alterna a sidenav e exibe o botão de menu acessível', () => {
    const { fixture, root } = setup();
    const toggle = root.querySelector(
      'button[aria-label="Alternar menu lateral"]',
    ) as HTMLButtonElement;
    expect(toggle).not.toBeNull();
    expect(byTestId(root, 'org-switcher')).not.toBeNull();
    expect(byTestId(root, 'user-menu-button')).not.toBeNull();
    expect(fixture.componentInstance).toBeTruthy();
  });
});
