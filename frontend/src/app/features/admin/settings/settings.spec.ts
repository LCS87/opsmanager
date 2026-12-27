import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { FormGroup } from '@angular/forms';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { TEST_ORG, signIn } from '../../../../testing/auth-testing';
import {
  byTestId,
  clickTestId,
  queryByTestId,
  setInputValue,
  textOf,
} from '../../../../testing/dom';
import { AuthService } from '../../../core/auth/auth.service';
import { Organization, Role } from '../../../core/models/api.models';
import { NotificationService } from '../../../core/notifications/notification.service';
import { Settings } from './settings';

const ORG: Organization = {
  id: TEST_ORG.id,
  name: 'Ação & Cia.',
  slug: 'acao-cia',
  document: null,
  timezone: 'America/Sao_Paulo',
  status: 'ACTIVE',
  createdAt: '2026-01-10T09:00:00Z',
  updatedAt: '2026-12-26T10:00:00Z',
};

interface SettingsInternals {
  form: FormGroup;
  save(): void;
  timezones: () => { value: string; label: string }[];
}

function setup(role: Role = 'ORG_ADMIN') {
  TestBed.configureTestingModule({
    imports: [Settings],
    providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
  });
  const http = TestBed.inject(HttpTestingController);
  const auth = TestBed.inject(AuthService);
  signIn(http, auth, { role });
  const fixture = TestBed.createComponent(Settings);
  fixture.detectChanges();
  return {
    fixture,
    root: fixture.nativeElement as HTMLElement,
    component: fixture.componentInstance as unknown as SettingsInternals,
    http,
    auth,
    notifications: TestBed.inject(NotificationService),
  };
}

function flushOrganization(http: HttpTestingController, organization: Organization = ORG) {
  const req = http.expectOne('/api/v1/organization');
  expect(req.request.method).toBe('GET');
  req.flush(organization);
}

describe('Settings', () => {
  it('ORG_ADMIN carrega os dados da organização no formulário', () => {
    const { fixture, root, http } = setup('ORG_ADMIN');
    flushOrganization(http);
    fixture.detectChanges();

    expect(byTestId<HTMLInputElement>(root, 'org-name-input').value).toBe('Ação & Cia.');
    expect(byTestId<HTMLInputElement>(root, 'org-document-input').value).toBe('');
    expect(textOf(root, 'org-slug')).toBe('acao-cia');
    expect(queryByTestId(root, 'readonly-banner')).toBeNull();
    expect(queryByTestId(root, 'save-organization-button')).not.toBeNull();
    expect(root.textContent).toContain('Opcional — pode informar com ou sem máscara.');
  });

  it('salva nome, documento e fuso, sincroniza o AuthService e notifica', () => {
    const updated: Organization = {
      ...ORG,
      name: 'Ação & Filhos',
      document: '11222333000181',
      timezone: 'America/Manaus',
    };
    const { fixture, root, http, auth, notifications, component } = setup('ORG_ADMIN');
    flushOrganization(http);
    fixture.detectChanges();

    setInputValue(root, 'org-name-input', '  Ação & Filhos  ');
    setInputValue(root, 'org-document-input', '11.222.333/0001-81');
    component.form.controls['timezone'].setValue('America/Manaus');
    fixture.detectChanges();
    clickTestId(root, 'save-organization-button');

    const req = http.expectOne('/api/v1/organization');
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({
      name: 'Ação & Filhos',
      timezone: 'America/Manaus',
      document: '11.222.333/0001-81',
    });
    req.flush(updated);
    fixture.detectChanges();

    expect(auth.activeOrganization()?.name).toBe('Ação & Filhos');
    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Configurações da organização atualizadas.',
    );
    expect(byTestId<HTMLInputElement>(root, 'org-name-input').value).toBe('Ação & Filhos');
    expect(byTestId<HTMLInputElement>(root, 'org-document-input').value).toBe('11222333000181');
  });

  it('omite o documento do payload quando o campo está vazio', () => {
    const { fixture, root, http, component } = setup('ORG_ADMIN');
    flushOrganization(http);
    fixture.detectChanges();

    component.save();

    const req = http.expectOne('/api/v1/organization');
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({
      name: 'Ação & Cia.',
      timezone: 'America/Sao_Paulo',
    });
    expect(req.request.body).not.toHaveProperty('document');
    req.flush(ORG);
    expect(root).toBeTruthy();
  });

  it('bloqueia o salvamento quando o documento informado é inválido', () => {
    const { fixture, root, http } = setup('ORG_ADMIN');
    flushOrganization(http);
    fixture.detectChanges();

    setInputValue(root, 'org-document-input', '123.456.789-00');
    fixture.detectChanges();

    expect(byTestId<HTMLButtonElement>(root, 'save-organization-button').disabled).toBe(true);
    expect(root.textContent).toContain('Informe um CPF ou CNPJ válido.');
    http.expectNone('/api/v1/organization');
  });

  it('inclui o fuso atual na lista quando ele não é um dos comuns', () => {
    const { fixture, component, http } = setup('ORG_ADMIN');
    flushOrganization(http, { ...ORG, timezone: 'America/Cuiaba' });
    fixture.detectChanges();

    expect(component.timezones()[0]).toEqual({
      value: 'America/Cuiaba',
      label: 'America/Cuiaba',
    });
    expect(component.form.controls['timezone'].value).toBe('America/Cuiaba');
  });

  it('exibe modo somente leitura para papéis sem permissão de edição', () => {
    const { fixture, root, http, component } = setup('MANAGER');
    flushOrganization(http);
    fixture.detectChanges();

    expect(textOf(root, 'readonly-banner')).toContain('Somente administradores');
    expect(queryByTestId(root, 'save-organization-button')).toBeNull();
    expect(component.form.disabled).toBe(true);

    component.save();
    http.expectNone((req) => req.method === 'PATCH');
  });

  it('exibe erro de carregamento e permite tentar novamente', () => {
    const { fixture, root, http, component } = setup('ORG_ADMIN');
    http
      .expectOne('/api/v1/organization')
      .flush(
        { detail: 'Não foi possível carregar a organização.' },
        { status: 500, statusText: 'Error' },
      );
    fixture.detectChanges();

    expect(root.textContent).toContain('Não foi possível carregar a organização.');
    const retry = Array.from(root.querySelectorAll('button')).find((button) =>
      button.textContent?.includes('Tentar novamente'),
    );
    retry?.click();
    flushOrganization(http);
    fixture.detectChanges();

    expect(component.form.controls['name'].value).toBe('Ação & Cia.');
    expect(byTestId<HTMLInputElement>(root, 'org-name-input').value).toBe('Ação & Cia.');
  });
});
