import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { AUTH_RESPONSE } from '../../../../testing/auth-testing';
import { byTestId, clickTestId, setInputValue, textOf } from '../../../../testing/dom';
import { NotificationService } from '../../../core/notifications/notification.service';
import { Register } from './register';

function setup() {
  TestBed.configureTestingModule({
    imports: [Register],
    providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
  });
  const fixture = TestBed.createComponent(Register);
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

interface RegisterFormValues {
  organizationName?: string;
  document?: string;
  adminName?: string;
  adminEmail?: string;
  password?: string;
  confirmPassword?: string;
}

function fillForm(root: HTMLElement, overrides: RegisterFormValues = {}): void {
  const values: Required<RegisterFormValues> = {
    organizationName: 'Ação & Cia.',
    document: '11.222.333/0001-81',
    adminName: 'Ana Souza',
    adminEmail: 'ana@example.com',
    password: 'Password#1',
    confirmPassword: 'Password#1',
    ...overrides,
  };
  setInputValue(root, 'organization-input', values.organizationName);
  setInputValue(root, 'document-input', values.document);
  setInputValue(root, 'admin-name-input', values.adminName);
  setInputValue(root, 'admin-email-input', values.adminEmail);
  setInputValue(root, 'password-input', values.password);
  setInputValue(root, 'confirm-password-input', values.confirmPassword);
}

describe('Register', () => {
  it('não envia formulário vazio e exibe validações locais', () => {
    const { fixture, root, http } = setup();

    clickTestId(root, 'submit-button');
    fixture.detectChanges();

    expect(root.textContent).toContain('Informe o nome da organização.');
    expect(root.textContent).toContain('Informe seu nome.');
    expect(root.textContent).toContain('Informe seu e-mail.');
    expect(root.textContent).toContain('A senha não atende à política de segurança.');
    http.expectNone('/api/v1/auth/register');
  });

  it('rejeita documento inválido antes de chamar a API', () => {
    const { fixture, root, http } = setup();
    fillForm(root, { document: '123.456.789-00' });
    fixture.detectChanges();

    clickTestId(root, 'submit-button');
    fixture.detectChanges();

    expect(root.textContent).toContain('Informe um CPF ou CNPJ válido.');
    http.expectNone('/api/v1/auth/register');
  });

  it('rejeita senhas diferentes com mensagem no campo de confirmação', () => {
    const { fixture, root, http } = setup();
    fillForm(root, { confirmPassword: 'OutraSenha#1' });
    fixture.detectChanges();

    clickTestId(root, 'submit-button');
    fixture.detectChanges();

    expect(root.textContent).toContain('As senhas não coincidem.');
    http.expectNone('/api/v1/auth/register');
  });

  it('atualiza o checklist de requisitos de senha', () => {
    const { fixture, root } = setup();
    setInputValue(root, 'password-input', 'Password#1');
    fixture.detectChanges();

    const met = root.querySelectorAll('.password-rules li.met');
    expect(met.length).toBe(5);
  });

  it('cadastra a organização, autentica, notifica e navega para /app', () => {
    const { fixture, root, http, notifications, navigateByUrl } = setup();
    fillForm(root);
    fixture.detectChanges();

    clickTestId(root, 'submit-button');

    const req = http.expectOne('/api/v1/auth/register');
    expect(req.request.body).toEqual({
      organizationName: 'Ação & Cia.',
      document: '11.222.333/0001-81',
      adminName: 'Ana Souza',
      adminEmail: 'ana@example.com',
      password: 'Password#1',
    });
    req.flush(AUTH_RESPONSE);

    expect(navigateByUrl).toHaveBeenCalledWith('/app');
    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Organização criada com sucesso. Bem-vindo(a)!',
    );
  });

  it('permite cadastro sem documento (opcional)', () => {
    const { fixture, root, http } = setup();
    fillForm(root, { document: '' });
    fixture.detectChanges();

    clickTestId(root, 'submit-button');

    const req = http.expectOne('/api/v1/auth/register');
    expect((req.request.body as Record<string, unknown>)['document']).toBeNull();
    req.flush(AUTH_RESPONSE);
  });

  it('exibe no banner o erro de conflito do backend (e-mail ou slug já usados)', () => {
    const { fixture, root, http, navigateByUrl } = setup();
    fillForm(root);
    fixture.detectChanges();

    clickTestId(root, 'submit-button');
    http.expectOne('/api/v1/auth/register').flush(
      {
        status: 409,
        detail: 'Já existe uma conta com este e-mail.',
        code: 'CONFLICT',
      },
      { status: 409, statusText: 'Conflict' },
    );
    fixture.detectChanges();

    expect(textOf(root, 'form-error')).toContain('Já existe uma conta com este e-mail.');
    expect(navigateByUrl).not.toHaveBeenCalled();
    expect(byTestId<HTMLButtonElement>(root, 'submit-button').disabled).toBe(false);
  });
});
