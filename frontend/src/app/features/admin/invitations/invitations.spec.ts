import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { FormGroup } from '@angular/forms';
import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialog, MatDialogRef } from '@angular/material/dialog';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { TEST_USER, signIn } from '../../../../testing/auth-testing';
import {
  byTestId,
  clickTestId,
  queryByTestId,
  setInputValue,
  textOf,
} from '../../../../testing/dom';
import { AuthService } from '../../../core/auth/auth.service';
import { Department, Invitation, InvitationCreated } from '../../../core/models/api.models';
import { NotificationService } from '../../../core/notifications/notification.service';
import { ConfirmDialog, ConfirmDialogData } from '../../../shared/ui/confirm-dialog';
import { InvitationCreateDialog, InvitationCreateDialogData } from './invitation-create-dialog';
import { Invitations } from './invitations';

const DEPT_ACTIVE: Department = {
  id: 'dept-1',
  name: 'Operações',
  active: true,
  createdAt: '2026-01-10T09:00:00Z',
  updatedAt: '2026-01-10T09:00:00Z',
};

const PENDING: Invitation = {
  id: 'inv-1',
  email: 'bruna@example.com',
  role: 'AGENT',
  departmentId: 'dept-1',
  departmentName: 'Operações',
  status: 'PENDING',
  invitedBy: TEST_USER.id,
  expiresAt: '2026-12-30T12:00:00Z',
  acceptedAt: null,
  revokedAt: null,
  createdAt: '2026-12-27T12:00:00Z',
};

const ACCEPTED: Invitation = {
  ...PENDING,
  id: 'inv-2',
  email: 'carla@example.com',
  status: 'ACCEPTED',
  acceptedAt: '2026-12-28T09:00:00Z',
};

const EXPIRED: Invitation = {
  ...PENDING,
  id: 'inv-3',
  email: 'davi@example.com',
  status: 'EXPIRED',
};

const REVOKED: Invitation = {
  ...PENDING,
  id: 'inv-4',
  email: 'eva@example.com',
  status: 'REVOKED',
  revokedAt: '2026-12-27T15:00:00Z',
};

function invitationsRequest(http: HttpTestingController) {
  return http.expectOne((req) => req.url === '/api/v1/invitations');
}

function departmentsRequest(http: HttpTestingController) {
  return http.expectOne((req) => req.url === '/api/v1/departments');
}

function flushInitialLoads(
  http: HttpTestingController,
  invitations: Invitation[] = [PENDING, ACCEPTED, EXPIRED, REVOKED],
  departments: Department[] = [DEPT_ACTIVE],
) {
  invitationsRequest(http).flush(invitations);
  const deptReq = departmentsRequest(http);
  expect(deptReq.request.params.get('active')).toBe('true');
  deptReq.flush(departments);
}

interface InvitationsInternals {
  filterForm: FormGroup;
  applyFilters(): void;
  clearFilters(): void;
  openCreate(): void;
  revoke(invitation: Invitation): void;
}

function setupInvitations(closedResults: unknown[] = []) {
  TestBed.configureTestingModule({
    imports: [Invitations],
    providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
  });
  const http = TestBed.inject(HttpTestingController);
  const auth = TestBed.inject(AuthService);
  signIn(http, auth);
  const afterClosed = vi.fn();
  const openSpy = vi.spyOn(MatDialog.prototype, 'open').mockImplementation(() => {
    const result = closedResults.length > 0 ? closedResults.shift() : undefined;
    return {
      afterClosed: () => {
        afterClosed();
        return of(result);
      },
    } as unknown as ReturnType<MatDialog['open']>;
  });
  const fixture = TestBed.createComponent(Invitations);
  fixture.detectChanges();
  return {
    fixture,
    root: fixture.nativeElement as HTMLElement,
    component: fixture.componentInstance as unknown as InvitationsInternals,
    http,
    openSpy,
    afterClosed,
    notifications: TestBed.inject(NotificationService),
  };
}

afterEach(() => {
  vi.restoreAllMocks();
});

describe('Invitations', () => {
  it('carrega convites e departamentos ativos e renderiza status e ações', () => {
    const { fixture, root, http } = setupInvitations();

    const listReq = invitationsRequest(http);
    expect(listReq.request.params.has('status')).toBe(false);
    listReq.flush([PENDING, ACCEPTED, EXPIRED, REVOKED]);
    const deptReq = departmentsRequest(http);
    expect(deptReq.request.params.get('active')).toBe('true');
    deptReq.flush([DEPT_ACTIVE]);
    fixture.detectChanges();

    const text = root.textContent ?? '';
    expect(text).toContain('bruna@example.com');
    expect(text).toContain('Pendente');
    expect(text).toContain('Aceito');
    expect(text).toContain('Expirado');
    expect(text).toContain('Revogado');
    expect(text).toContain('Operações');
    expect(text).toContain('Agente');
    // Apenas convites pendentes podem ser revogados.
    expect(root.querySelectorAll('[data-testid="revoke-invitation-button"]')).toHaveLength(1);
  });

  it('exibe estado vazio quando não há convites', () => {
    const { fixture, root, http } = setupInvitations();
    flushInitialLoads(http, []);
    fixture.detectChanges();

    expect(textOf(root, 'invitations-empty')).toContain('Nenhum convite encontrado');
  });

  it('filtra por status, limpa filtros e recarrega', () => {
    const { fixture, http, component } = setupInvitations();
    flushInitialLoads(http);
    fixture.detectChanges();

    component.filterForm.controls['status'].setValue('REVOKED');
    component.applyFilters();
    const filtered = invitationsRequest(http);
    expect(filtered.request.params.get('status')).toBe('REVOKED');
    filtered.flush([REVOKED]);

    component.clearFilters();
    const cleared = invitationsRequest(http);
    expect(cleared.request.params.has('status')).toBe(false);
    cleared.flush([]);
  });

  it('abre o diálogo de criação com departamentos ativos, notifica e recarrega', () => {
    const created: InvitationCreated = { ...PENDING, id: 'inv-9', token: 'token-9' };
    const { http, component, openSpy, notifications } = setupInvitations([created]);
    flushInitialLoads(http, [PENDING], [DEPT_ACTIVE]);

    component.openCreate();

    expect(openSpy).toHaveBeenCalledTimes(1);
    const [dialogComponent, config] = openSpy.mock.calls[0] as unknown as [
      unknown,
      { data: InvitationCreateDialogData },
    ];
    expect(dialogComponent).toBe(InvitationCreateDialog);
    expect(config.data).toEqual({ departments: [DEPT_ACTIVE] });
    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Convite criado para bruna@example.com.',
    );
    invitationsRequest(http).flush([PENDING, created]);
  });

  it('recarrega mesmo quando o diálogo é fechado sem criar convite', () => {
    const { http, component, notifications } = setupInvitations([null]);
    flushInitialLoads(http);

    component.openCreate();

    expect(notifications.notifications()).toEqual([]);
    invitationsRequest(http).flush([PENDING]);
  });

  it('revoga convite após confirmação e recarrega a lista', () => {
    const { http, component, openSpy, notifications } = setupInvitations([true]);
    flushInitialLoads(http);

    component.revoke(PENDING);

    const [dialogComponent, config] = openSpy.mock.calls[0] as unknown as [
      unknown,
      { data: ConfirmDialogData },
    ];
    expect(dialogComponent).toBe(ConfirmDialog);
    expect(config.data.title).toBe('Revogar convite');
    expect(config.data.message).toContain('bruna@example.com');
    expect(config.data.confirmLabel).toBe('Revogar');
    expect(config.data.destructive).toBe(true);

    const deleteReq = http.expectOne('/api/v1/invitations/inv-1');
    expect(deleteReq.request.method).toBe('DELETE');
    deleteReq.flush(null, { status: 204, statusText: 'No Content' });

    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Convite revogado com sucesso.',
    );
    invitationsRequest(http).flush([{ ...PENDING, status: 'REVOKED' }]);
  });

  it('não revoga quando a confirmação é cancelada', () => {
    const { http, component, notifications } = setupInvitations([false]);
    flushInitialLoads(http);

    component.revoke(PENDING);

    http.expectNone('/api/v1/invitations/inv-1');
    expect(notifications.notifications()).toEqual([]);
  });

  it('recarrega a lista se a revogação falhar (ex.: convite expirado)', () => {
    const { http, component, notifications } = setupInvitations([true]);
    flushInitialLoads(http);

    component.revoke(PENDING);

    http
      .expectOne('/api/v1/invitations/inv-1')
      .flush(
        { detail: 'Convite expirado. Solicite um novo convite.', code: 'BUSINESS_RULE_VIOLATION' },
        { status: 400, statusText: 'Bad Request' },
      );

    expect(notifications.notifications().map((n) => n.message)).not.toContain(
      'Convite revogado com sucesso.',
    );
    invitationsRequest(http).flush([]);
  });
});

interface InvitationDialogInternals {
  form: FormGroup;
  submit(): void;
  copyLink(): Promise<void>;
}

function setupDialog(departments: Department[] = [DEPT_ACTIVE]) {
  const close = vi.fn();
  TestBed.configureTestingModule({
    imports: [InvitationCreateDialog],
    providers: [
      provideHttpClient(),
      provideHttpClientTesting(),
      { provide: MAT_DIALOG_DATA, useValue: { departments } },
      { provide: MatDialogRef, useValue: { close } },
    ],
  });
  const fixture = TestBed.createComponent(InvitationCreateDialog);
  fixture.detectChanges();
  return {
    fixture,
    root: fixture.nativeElement as HTMLElement,
    component: fixture.componentInstance as unknown as InvitationDialogInternals,
    http: TestBed.inject(HttpTestingController),
    notifications: TestBed.inject(NotificationService),
    close,
  };
}

describe('InvitationCreateDialog', () => {
  it('valida e-mail obrigatório antes de chamar a API', () => {
    const { fixture, root, component, http } = setupDialog();

    component.submit();
    fixture.detectChanges();

    expect(root.textContent).toContain('Informe o e-mail.');
    http.expectNone('/api/v1/invitations');
  });

  it('valida formato de e-mail', () => {
    const { fixture, root, component, http } = setupDialog();
    setInputValue(root, 'invitation-email-input', 'sem-arroba');
    fixture.detectChanges();

    component.submit();
    fixture.detectChanges();

    expect(root.textContent).toContain('Informe um e-mail válido.');
    http.expectNone('/api/v1/invitations');
  });

  it('cria o convite com papel padrão AGENT e exibe o link de uso único', () => {
    const created: InvitationCreated = {
      ...PENDING,
      id: 'inv-10',
      email: 'nova@example.com',
      token: 'tok/123',
      role: 'AGENT',
    };
    const { fixture, root, component, http, close } = setupDialog();
    setInputValue(root, 'invitation-email-input', 'nova@example.com');
    fixture.detectChanges();

    component.submit();

    const req = http.expectOne('/api/v1/invitations');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      email: 'nova@example.com',
      role: 'AGENT',
      departmentId: null,
    });
    req.flush(created);
    fixture.detectChanges();

    expect(textOf(root, 'invitation-created-banner')).toContain('nova@example.com');
    expect(byTestId<HTMLInputElement>(root, 'invitation-link-input').value).toBe(
      `${location.origin}/invitations/tok%2F123/accept`,
    );
    expect(queryByTestId(root, 'invitation-email-input')).toBeNull();

    clickTestId(root, 'finish-invitation-button');
    expect(close).toHaveBeenCalledWith(created);
  });

  it('envia papel e departamento escolhidos', () => {
    const { root, component, http } = setupDialog();
    setInputValue(root, 'invitation-email-input', 'gerente@example.com');
    component.form.patchValue({ role: 'MANAGER', departmentId: DEPT_ACTIVE.id });

    component.submit();

    const req = http.expectOne('/api/v1/invitations');
    expect(req.request.body).toEqual({
      email: 'gerente@example.com',
      role: 'MANAGER',
      departmentId: DEPT_ACTIVE.id,
    });
    req.flush({ ...PENDING, id: 'inv-11', token: 'tok' });
  });

  it('mapeia erro de validação do backend para o campo de e-mail', () => {
    const { fixture, root, component, http } = setupDialog();
    setInputValue(root, 'invitation-email-input', 'nova@example.com');
    fixture.detectChanges();

    component.submit();
    http.expectOne('/api/v1/invitations').flush(
      {
        status: 400,
        detail: 'Um ou mais campos estão inválidos.',
        code: 'VALIDATION_ERROR',
        errors: [{ field: 'email', message: 'E-mail já utilizado por outro usuário.' }],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();

    expect(root.textContent).toContain('E-mail já utilizado por outro usuário.');
    expect(queryByTestId(root, 'invitation-dialog-error')).toBeNull();
  });

  it('exibe banner para erro de negócio (e-mail já pertence à organização)', () => {
    const { fixture, root, component, http } = setupDialog();
    setInputValue(root, 'invitation-email-input', 'ana@example.com');
    fixture.detectChanges();

    component.submit();
    http.expectOne('/api/v1/invitations').flush(
      {
        status: 409,
        detail: 'Este e-mail já pertence à organização.',
        code: 'CONFLICT',
      },
      { status: 409, statusText: 'Conflict' },
    );
    fixture.detectChanges();

    expect(textOf(root, 'invitation-dialog-error')).toContain(
      'Este e-mail já pertence à organização.',
    );
    expect(queryByTestId(root, 'invitation-created-banner')).toBeNull();
  });

  it('copia o link do convite e informa quando a cópia falha', async () => {
    const clipboard = { writeText: vi.fn().mockResolvedValue(undefined) };
    Object.defineProperty(navigator, 'clipboard', { value: clipboard, configurable: true });
    const { fixture, root, component, http, notifications } = setupDialog();
    setInputValue(root, 'invitation-email-input', 'nova@example.com');
    component.submit();
    http.expectOne('/api/v1/invitations').flush({ ...PENDING, id: 'inv-12', token: 'abc' });
    fixture.detectChanges();

    await component.copyLink();
    fixture.detectChanges();

    expect(clipboard.writeText).toHaveBeenCalledWith(`${location.origin}/invitations/abc/accept`);
    expect(root.textContent).toContain('Link copiado para a área de transferência.');
    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Link do convite copiado.',
    );

    clipboard.writeText.mockRejectedValueOnce(new Error('negado'));
    await component.copyLink();
    fixture.detectChanges();

    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Não foi possível copiar automaticamente. Selecione o link e copie.',
    );
  });
});
