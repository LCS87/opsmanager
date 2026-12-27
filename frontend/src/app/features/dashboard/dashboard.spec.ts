import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { TEST_ORG, TEST_USER, signIn } from '../../../testing/auth-testing';
import { queryByTestId, textOf } from '../../../testing/dom';
import { AuthService } from '../../core/auth/auth.service';
import { OrganizationSummary, Role } from '../../core/models/api.models';
import { Dashboard } from './dashboard';

function setup(role: Role = 'ORG_ADMIN', organizations?: OrganizationSummary[]) {
  TestBed.configureTestingModule({
    imports: [Dashboard],
    providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
  });
  const http = TestBed.inject(HttpTestingController);
  const auth = TestBed.inject(AuthService);
  signIn(http, auth, { role, organizations });
  const fixture = TestBed.createComponent(Dashboard);
  fixture.detectChanges();
  return { root: fixture.nativeElement as HTMLElement, http };
}

describe('Dashboard', () => {
  it('cumprimenta o usuário e resume organização, papel e conta', () => {
    const { root } = setup('ORG_ADMIN');

    expect(textOf(root, 'dashboard-greeting')).toBe('Olá, Ana!');
    expect(textOf(root, 'active-org-name')).toBe('Ação & Cia.');
    expect(textOf(root, 'user-name')).toBe(TEST_USER.name);
    expect(root.textContent).toContain('Administrador');
    expect(root.textContent).toContain(TEST_USER.email);
  });

  it('mostra todos os atalhos para ORG_ADMIN', () => {
    const { root } = setup('ORG_ADMIN');

    for (const route of [
      '/app/convites',
      '/app/membros',
      '/app/departamentos',
      '/app/sla',
      '/app/configuracoes',
      '/app/auditoria',
      '/app/perfil',
    ]) {
      expect(queryByTestId(root, `shortcut-${route}`), route).not.toBeNull();
    }
  });

  it('mostra apenas atalhos coerentes com o papel do AGENT', () => {
    const { root } = setup('AGENT');

    expect(queryByTestId(root, 'shortcut-/app/convites')).toBeNull();
    expect(queryByTestId(root, 'shortcut-/app/membros')).toBeNull();
    expect(queryByTestId(root, 'shortcut-/app/auditoria')).toBeNull();
    expect(queryByTestId(root, 'shortcut-/app/configuracoes')).toBeNull();
    expect(queryByTestId(root, 'shortcut-/app/departamentos')).not.toBeNull();
    expect(queryByTestId(root, 'shortcut-/app/perfil')).not.toBeNull();
  });

  it('informa a quantidade de organizações do usuário', () => {
    const second: OrganizationSummary = {
      ...TEST_ORG,
      id: 'outra-org',
      name: 'Segunda Org',
    };
    const { root } = setup('ORG_ADMIN', [TEST_ORG, second]);

    expect(root.textContent).toContain('Organizações');
    expect(root.textContent).toContain('2');
  });
});
