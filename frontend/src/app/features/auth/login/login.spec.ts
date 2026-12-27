import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';
import { AUTH_RESPONSE } from '../../../../testing/auth-testing';
import {
  byTestId,
  clickTestId,
  queryByTestId,
  setInputValue,
  textOf,
} from '../../../../testing/dom';
import { NotificationService } from '../../../core/notifications/notification.service';
import { Login } from './login';

function setup(query: Record<string, string> = {}) {
  TestBed.configureTestingModule({
    imports: [Login],
    providers: [
      provideHttpClient(),
      provideHttpClientTesting(),
      provideRouter([]),
      {
        provide: ActivatedRoute,
        useValue: { snapshot: { queryParamMap: convertToParamMap(query) } },
      },
    ],
  });
  const fixture = TestBed.createComponent(Login);
  fixture.detectChanges();
  const router = TestBed.inject(Router);
  const navigateByUrl = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  return {
    fixture,
    root: fixture.nativeElement as HTMLElement,
    http: TestBed.inject(HttpTestingController),
    notifications: TestBed.inject(NotificationService),
    navigateByUrl,
  };
}

function fillCredentials(root: HTMLElement, email = 'ana@example.com', password = 'Password#1') {
  setInputValue(root, 'email-input', email);
  setInputValue(root, 'password-input', password);
}

describe('Login', () => {
  it('pré-preenche o e-mail e mostra o banner após aceitar um convite', () => {
    const { root } = setup({ email: 'bruna@example.com', invitationAccepted: '1' });

    expect(byTestId<HTMLInputElement>(root, 'email-input').value).toBe('bruna@example.com');
    expect(textOf(root, 'info-banner')).toContain('Convite aceito!');
  });

  it('informa quando a sessão expirou', () => {
    const { root } = setup({ sessionExpired: '1' });

    expect(textOf(root, 'info-banner')).toContain('Sua sessão expirou');
  });

  it('informa quando a senha foi alterada', () => {
    const { root } = setup({ passwordChanged: '1' });

    expect(textOf(root, 'info-banner')).toContain('Senha alterada com sucesso');
  });

  it('valida campos obrigatórios e não envia requisição com formulário vazio', () => {
    const { fixture, root, http } = setup();

    clickTestId(root, 'submit-button');
    fixture.detectChanges();

    expect(root.textContent).toContain('Informe seu e-mail.');
    expect(root.textContent).toContain('Informe sua senha.');
    http.expectNone('/api/v1/auth/login');
  });

  it('autentica com credenciais válidas, notifica e navega para o returnUrl seguro', () => {
    const { fixture, root, http, notifications, navigateByUrl } = setup({
      returnUrl: '/app/membros',
    });
    fillCredentials(root, ' ana@example.com ', 'Password#1');
    fixture.detectChanges();

    clickTestId(root, 'submit-button');

    const req = http.expectOne('/api/v1/auth/login');
    expect(req.request.body).toEqual({ email: 'ana@example.com', password: 'Password#1' });
    req.flush(AUTH_RESPONSE);

    expect(navigateByUrl).toHaveBeenCalledWith('/app/membros');
    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Bem-vindo(a), Ana Souza!',
    );
  });

  it('usa /app quando o returnUrl é externo ou aponta para o login', () => {
    const { fixture, root, http, navigateByUrl } = setup({
      returnUrl: 'https://evil.example/phish',
    });
    fillCredentials(root);
    fixture.detectChanges();

    clickTestId(root, 'submit-button');
    http.expectOne('/api/v1/auth/login').flush(AUTH_RESPONSE);

    expect(navigateByUrl).toHaveBeenCalledWith('/app');
  });

  it('mostra no banner a mensagem genérica de credenciais inválidas e mantém o formulário', () => {
    const { fixture, root, http, navigateByUrl } = setup();
    fillCredentials(root, 'ana@example.com', 'SenhaErrada#1');
    fixture.detectChanges();

    clickTestId(root, 'submit-button');
    http.expectOne('/api/v1/auth/login').flush(
      {
        status: 401,
        detail: 'E-mail ou senha incorretos.',
        code: 'INVALID_CREDENTIALS',
        errors: [],
      },
      { status: 401, statusText: 'Unauthorized' },
    );
    fixture.detectChanges();

    expect(textOf(root, 'form-error')).toContain('E-mail ou senha incorretos.');
    expect(navigateByUrl).not.toHaveBeenCalled();
    expect(byTestId<HTMLButtonElement>(root, 'submit-button').disabled).toBe(false);
  });

  it('exibe a mensagem de bloqueio temporário (423)', () => {
    const { fixture, root, http } = setup();
    fillCredentials(root);
    fixture.detectChanges();

    clickTestId(root, 'submit-button');
    http.expectOne('/api/v1/auth/login').flush(
      {
        status: 423,
        detail: 'Conta temporariamente bloqueada. Tente novamente em 15 minutos.',
        code: 'ACCOUNT_LOCKED',
      },
      { status: 423, statusText: 'Locked' },
    );
    fixture.detectChanges();

    expect(textOf(root, 'form-error')).toContain('Conta temporariamente bloqueada');
  });

  it('mapeia erros de validação do backend para o campo correspondente', () => {
    const { fixture, root, http } = setup();
    fillCredentials(root, 'ana@example.com', 'Password#1');
    fixture.detectChanges();

    clickTestId(root, 'submit-button');
    http.expectOne('/api/v1/auth/login').flush(
      {
        status: 400,
        detail: 'Um ou mais campos estão inválidos.',
        code: 'VALIDATION_ERROR',
        errors: [{ field: 'email', message: 'E-mail inválido.' }],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();

    expect(root.textContent).toContain('E-mail inválido.');
    expect(queryByTestId(root, 'form-error')).toBeNull();
  });

  it('alterna a visibilidade da senha', () => {
    const { fixture, root } = setup();
    const passwordField = byTestId<HTMLInputElement>(root, 'password-input').closest(
      'mat-form-field',
    );
    expect(byTestId<HTMLInputElement>(root, 'password-input').type).toBe('password');

    passwordField?.querySelector('button')?.click();
    fixture.detectChanges();

    expect(byTestId<HTMLInputElement>(root, 'password-input').type).toBe('text');
  });
});
