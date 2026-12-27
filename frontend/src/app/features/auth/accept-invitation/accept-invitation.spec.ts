import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';
import {
  byTestId,
  clickTestId,
  queryByTestId,
  setInputValue,
  textOf,
} from '../../../../testing/dom';
import { NotificationService } from '../../../core/notifications/notification.service';
import { AcceptInvitation } from './accept-invitation';

function setup(token: string | null = 'convite-token-123') {
  TestBed.configureTestingModule({
    imports: [AcceptInvitation],
    providers: [
      provideHttpClient(),
      provideHttpClientTesting(),
      provideRouter([]),
      {
        provide: ActivatedRoute,
        useValue: { snapshot: { paramMap: convertToParamMap(token === null ? {} : { token }) } },
      },
    ],
  });
  const fixture = TestBed.createComponent(AcceptInvitation);
  fixture.detectChanges();
  const router = TestBed.inject(Router);
  const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
  return {
    fixture,
    root: fixture.nativeElement as HTMLElement,
    http: TestBed.inject(HttpTestingController),
    notifications: TestBed.inject(NotificationService),
    navigate,
  };
}

function fillForm(
  root: HTMLElement,
  name = 'Bruna Lima',
  password = 'Password#1',
  confirm = password,
) {
  setInputValue(root, 'name-input', name);
  setInputValue(root, 'password-input', password);
  setInputValue(root, 'confirm-password-input', confirm);
}

describe('AcceptInvitation', () => {
  it('mostra estado terminal quando não há token na rota', () => {
    const { root, http } = setup(null);

    expect(textOf(root, 'terminal-error')).toContain('Link de convite inválido');
    expect(queryByTestId(root, 'submit-button')).toBeNull();
    http.expectNone(() => true);
  });

  it('valida nome, política de senha e confirmação antes de enviar', () => {
    const { fixture, root, http } = setup();

    clickTestId(root, 'submit-button');
    fixture.detectChanges();
    expect(root.textContent).toContain('Informe seu nome.');
    expect(root.textContent).toContain('A senha não atende à política de segurança.');

    fillForm(root, 'Bruna Lima', 'Password#1', 'Diferente#1');
    fixture.detectChanges();
    clickTestId(root, 'submit-button');
    fixture.detectChanges();
    expect(root.textContent).toContain('As senhas não coincidem.');
    http.expectNone('/api/v1/invitations/convite-token-123/accept');
  });

  it('aceita o convite e navega para o login com e-mail pré-preenchido', () => {
    const { fixture, root, http, notifications, navigate } = setup();
    fillForm(root, '  Bruna Lima ', 'Password#1');
    fixture.detectChanges();

    clickTestId(root, 'submit-button');

    const req = http.expectOne('/api/v1/invitations/convite-token-123/accept');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ name: 'Bruna Lima', password: 'Password#1' });
    req.flush({
      organizationId: 'org-1',
      organizationName: 'Ação & Cia',
      email: 'bruna@example.com',
      role: 'AGENT',
    });

    expect(navigate).toHaveBeenCalledWith(['/login'], {
      queryParams: { email: 'bruna@example.com', invitationAccepted: 1 },
    });
    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Convite aceito! Bem-vindo(a) à Ação & Cia.',
    );
  });

  it('exibe estado terminal para convite inválido (404)', () => {
    const { fixture, root, http } = setup();
    fillForm(root);
    fixture.detectChanges();

    clickTestId(root, 'submit-button');
    http
      .expectOne('/api/v1/invitations/convite-token-123/accept')
      .flush(
        { status: 404, detail: 'Convite inválido.', code: 'NOT_FOUND' },
        { status: 404, statusText: 'Not Found' },
      );
    fixture.detectChanges();

    expect(textOf(root, 'terminal-error')).toContain('Convite inválido.');
    expect(queryByTestId(root, 'submit-button')).toBeNull();
  });

  it('exibe estado terminal para convite expirado, revogado ou já aceito', () => {
    for (const detail of [
      'Convite expirado. Solicite um novo convite.',
      'Convite já foi aceito.',
      'Convite foi revogado.',
    ]) {
      const { fixture, root, http } = setup();
      fillForm(root);
      fixture.detectChanges();
      clickTestId(root, 'submit-button');
      http
        .expectOne('/api/v1/invitations/convite-token-123/accept')
        .flush(
          { status: 400, detail, code: 'BUSINESS_RULE_VIOLATION' },
          { status: 400, statusText: 'Bad Request' },
        );
      fixture.detectChanges();

      expect(textOf(root, 'terminal-error')).toContain(detail);
      TestBed.resetTestingModule();
    }
  });

  it('mostra banner (e não estado terminal) para erros de negócio não relacionados ao convite', () => {
    const { fixture, root, http } = setup();
    fillForm(root);
    fixture.detectChanges();

    clickTestId(root, 'submit-button');
    http.expectOne('/api/v1/invitations/convite-token-123/accept').flush(
      {
        status: 400,
        detail: 'A senha não atende à política de segurança.',
        code: 'BUSINESS_RULE_VIOLATION',
      },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();

    expect(textOf(root, 'form-error')).toContain('A senha não atende à política de segurança.');
    expect(queryByTestId(root, 'submit-button')).not.toBeNull();
    expect(byTestId<HTMLButtonElement>(root, 'submit-button').disabled).toBe(false);
  });
});
