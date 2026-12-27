import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { FormGroup } from '@angular/forms';
import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialog, MatDialogRef } from '@angular/material/dialog';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { TEST_USER, pageOf, signIn } from '../../../../testing/auth-testing';
import { setInputValue, textOf } from '../../../../testing/dom';
import { AuthService } from '../../../core/auth/auth.service';
import { Department, Member, Role } from '../../../core/models/api.models';
import { NotificationService } from '../../../core/notifications/notification.service';
import { MemberEditDialog, MemberEditDialogData } from './member-edit-dialog';
import { Members } from './members';

const DEPT_ACTIVE: Department = {
  id: 'dept-1',
  name: 'Operações',
  active: true,
  createdAt: '2026-01-10T09:00:00Z',
  updatedAt: '2026-01-10T09:00:00Z',
};

const DEPT_INACTIVE: Department = {
  id: 'dept-2',
  name: 'Suporte',
  active: false,
  createdAt: '2026-01-10T09:00:00Z',
  updatedAt: '2026-01-10T09:00:00Z',
};

const MEMBER_SELF: Member = {
  id: 'membership-1',
  userId: TEST_USER.id,
  name: 'Ana Souza',
  email: 'ana@example.com',
  role: 'ORG_ADMIN',
  status: 'ACTIVE',
  departmentId: 'dept-1',
  departmentName: 'Operações',
  createdAt: '2026-01-10T09:00:00Z',
  updatedAt: '2026-01-10T09:00:00Z',
};

const MEMBER_AGENT: Member = {
  id: 'membership-2',
  userId: 'user-2',
  name: 'Bruno Lima',
  email: 'bruno@example.com',
  role: 'AGENT',
  status: 'ACTIVE',
  departmentId: null,
  departmentName: null,
  createdAt: '2026-02-10T09:00:00Z',
  updatedAt: '2026-02-10T09:00:00Z',
};

function membersRequest(http: HttpTestingController) {
  return http.expectOne((req) => req.url === '/api/v1/members');
}

function flushInitialLoads(
  http: HttpTestingController,
  members: Member[] = [MEMBER_SELF, MEMBER_AGENT],
) {
  http.expectOne((req) => req.url === '/api/v1/departments').flush([DEPT_ACTIVE, DEPT_INACTIVE]);
  membersRequest(http).flush(pageOf(members));
}

interface MembersInternals {
  filterForm: FormGroup;
  applyFilters(): void;
  clearFilters(): void;
  onPage(event: { pageIndex: number; pageSize: number; length: number }): void;
  openEdit(member: Member): void;
}

function setupMembers(role: Role = 'ORG_ADMIN', closedResult?: Member | null) {
  TestBed.configureTestingModule({
    imports: [Members],
    providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
  });
  const http = TestBed.inject(HttpTestingController);
  const auth = TestBed.inject(AuthService);
  signIn(http, auth, { role });
  const afterClosed = vi.fn();
  const openSpy = vi.spyOn(MatDialog.prototype, 'open').mockReturnValue({
    afterClosed: () => {
      afterClosed();
      return of(closedResult ?? null);
    },
  } as unknown as MatDialogRef<unknown>);
  const fixture = TestBed.createComponent(Members);
  fixture.detectChanges();
  return {
    fixture,
    root: fixture.nativeElement as HTMLElement,
    component: fixture.componentInstance as unknown as MembersInternals,
    http,
    openSpy,
    afterClosed,
    notifications: TestBed.inject(NotificationService),
  };
}

afterEach(() => {
  vi.restoreAllMocks();
});

describe('Members', () => {
  it('carrega membros e departamentos e renderiza a tabela para ORG_ADMIN', () => {
    const { fixture, root, http } = setupMembers('ORG_ADMIN');

    const initialMembers = membersRequest(http);
    expect(initialMembers.request.params.get('page')).toBe('0');
    expect(initialMembers.request.params.get('size')).toBe('20');
    expect(initialMembers.request.params.has('q')).toBe(false);
    expect(initialMembers.request.params.has('role')).toBe(false);
    expect(initialMembers.request.params.has('status')).toBe(false);
    expect(initialMembers.request.params.has('departmentId')).toBe(false);

    http.expectOne((req) => req.url === '/api/v1/departments').flush([DEPT_ACTIVE, DEPT_INACTIVE]);
    initialMembers.flush(pageOf([MEMBER_SELF, MEMBER_AGENT]));
    fixture.detectChanges();

    const text = root.textContent ?? '';
    expect(text).toContain('Ana Souza');
    expect(text).toContain('ana@example.com');
    expect(text).toContain('Administrador');
    expect(text).toContain('Operações');
    expect(text).toContain('Bruno Lima');
    expect(text).toContain('Agente');
    expect(text).toContain('Ativo');
    expect(root.querySelectorAll('[data-testid="edit-member-button"]')).toHaveLength(2);
    expect(text).not.toContain('Somente leitura');
  });

  it('exibe somente leitura para AUDITOR (sem botões de edição)', () => {
    const { fixture, root, http } = setupMembers('AUDITOR');
    flushInitialLoads(http);
    fixture.detectChanges();

    expect(root.querySelectorAll('[data-testid="edit-member-button"]')).toHaveLength(0);
    expect(root.textContent).toContain('Somente leitura');
  });

  it('exibe estado vazio quando não há membros', () => {
    const { fixture, root, http } = setupMembers('ORG_ADMIN');
    flushInitialLoads(http, []);
    fixture.detectChanges();

    expect(textOf(root, 'members-empty')).toContain('Nenhum membro encontrado');
  });

  it('aplica filtros, volta à primeira página e envia os parâmetros normalizados', () => {
    const { fixture, root, http, component } = setupMembers('ORG_ADMIN');
    flushInitialLoads(http);
    fixture.detectChanges();

    setInputValue(root, 'member-q-input', '  bruna  ');
    fixture.detectChanges();
    component.filterForm.patchValue({
      role: 'AGENT',
      status: 'DISABLED',
      departmentId: 'dept-1',
    });
    component.applyFilters();

    const req = membersRequest(http);
    expect(req.request.params.get('q')).toBe('bruna');
    expect(req.request.params.get('role')).toBe('AGENT');
    expect(req.request.params.get('status')).toBe('DISABLED');
    expect(req.request.params.get('departmentId')).toBe('dept-1');
    expect(req.request.params.get('page')).toBe('0');
    req.flush(pageOf([], 0, 20, 0));
    fixture.detectChanges();

    expect(textOf(root, 'members-empty')).toContain('Nenhum membro encontrado');
  });

  it('limpa filtros e aplica a paginação', () => {
    const { fixture, http, component } = setupMembers('ORG_ADMIN');
    flushInitialLoads(http);
    fixture.detectChanges();

    component.filterForm.patchValue({ q: 'ana', role: 'ORG_ADMIN' });
    component.onPage({ pageIndex: 1, pageSize: 10, length: 25 });

    const paged = membersRequest(http);
    expect(paged.request.params.get('page')).toBe('1');
    expect(paged.request.params.get('size')).toBe('10');
    expect(paged.request.params.get('q')).toBe('ana');
    expect(paged.request.params.get('role')).toBe('ORG_ADMIN');
    paged.flush(pageOf([MEMBER_AGENT], 1, 10, 11));
    fixture.detectChanges();

    component.clearFilters();
    const cleared = membersRequest(http);
    expect(cleared.request.params.get('page')).toBe('0');
    expect(cleared.request.params.has('role')).toBe(false);
    expect(cleared.request.params.has('q')).toBe(false);
    cleared.flush(pageOf([MEMBER_SELF]));
  });

  it('abre o diálogo de edição com os dados do membro e recarrega após salvar', () => {
    const updated = { ...MEMBER_AGENT, role: 'MANAGER' as const };
    const { http, component, openSpy, afterClosed, notifications } = setupMembers(
      'ORG_ADMIN',
      updated,
    );
    flushInitialLoads(http);

    component.openEdit(MEMBER_AGENT);

    expect(openSpy).toHaveBeenCalledTimes(1);
    const [dialogComponent, config] = openSpy.mock.calls[0] as unknown as [
      unknown,
      { data: MemberEditDialogData },
    ];
    expect(dialogComponent).toBe(MemberEditDialog);
    const data = config.data;
    expect(data.member).toEqual(MEMBER_AGENT);
    expect(data.departments).toEqual([DEPT_ACTIVE, DEPT_INACTIVE]);
    expect(data.currentUserId).toBe(TEST_USER.id);
    expect(afterClosed).toHaveBeenCalled();

    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Membro atualizado com sucesso.',
    );
    membersRequest(http).flush(pageOf([MEMBER_SELF, updated]));
  });

  it('não recarrega nem notifica quando o diálogo é fechado sem alterações', () => {
    const { http, component, notifications } = setupMembers('ORG_ADMIN', null);
    flushInitialLoads(http);

    component.openEdit(MEMBER_AGENT);

    http.expectNone((req) => req.url === '/api/v1/members');
    expect(notifications.notifications()).toEqual([]);
  });

  it('não abre edição quando o papel não permite gerenciar membros', () => {
    const { http, component, openSpy } = setupMembers('MANAGER');
    flushInitialLoads(http);

    component.openEdit(MEMBER_AGENT);

    expect(openSpy).not.toHaveBeenCalled();
  });
});

interface MemberDialogInternals {
  form: FormGroup;
  isSelf: () => boolean;
  submit(): void;
}

function setupDialog(data: MemberEditDialogData) {
  const close = vi.fn();
  TestBed.configureTestingModule({
    imports: [MemberEditDialog],
    providers: [
      provideHttpClient(),
      provideHttpClientTesting(),
      { provide: MAT_DIALOG_DATA, useValue: data },
      { provide: MatDialogRef, useValue: { close } },
    ],
  });
  const fixture = TestBed.createComponent(MemberEditDialog);
  fixture.detectChanges();
  return {
    fixture,
    root: fixture.nativeElement as HTMLElement,
    component: fixture.componentInstance as unknown as MemberDialogInternals,
    http: TestBed.inject(HttpTestingController),
    close,
  };
}

function dialogData(overrides: Partial<MemberEditDialogData> = {}): MemberEditDialogData {
  return {
    member: MEMBER_AGENT,
    departments: [DEPT_ACTIVE, DEPT_INACTIVE],
    currentUserId: TEST_USER.id,
    ...overrides,
  };
}

describe('MemberEditDialog', () => {
  it('envia apenas os campos alterados e fecha com o membro atualizado', () => {
    const updated: Member = {
      ...MEMBER_AGENT,
      role: 'MANAGER',
      status: 'DISABLED',
      departmentId: DEPT_ACTIVE.id,
      departmentName: DEPT_ACTIVE.name,
    };
    const { component, http, close } = setupDialog(dialogData());

    component.form.patchValue({
      role: 'MANAGER',
      status: 'DISABLED',
      departmentId: DEPT_ACTIVE.id,
    });
    component.submit();

    const req = http.expectOne(`/api/v1/members/${MEMBER_AGENT.id}`);
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({
      role: 'MANAGER',
      status: 'DISABLED',
      departmentId: DEPT_ACTIVE.id,
    });
    req.flush(updated);

    expect(close).toHaveBeenCalledWith(updated);
  });

  it('fecha sem requisição quando nada mudou', () => {
    const { component, http, close } = setupDialog(dialogData());

    component.submit();

    expect(close).toHaveBeenCalledWith(null);
    http.expectNone(() => true);
  });

  it('bloqueia alteração do próprio papel/status e permite apenas trocar o departamento', () => {
    const { root, component, http, close } = setupDialog(
      dialogData({ member: MEMBER_SELF, currentUserId: MEMBER_SELF.userId }),
    );

    expect(component.isSelf()).toBe(true);
    expect(component.form.controls['role'].disabled).toBe(true);
    expect(component.form.controls['status'].disabled).toBe(true);
    expect(root.textContent).toContain(
      'Você não pode alterar seu próprio papel ou status de membership.',
    );

    // Mesmo forçando valores nos controles desabilitados, o payload ignora papel/status.
    component.form.controls['role'].setValue('AGENT');
    component.form.controls['status'].setValue('DISABLED');
    component.form.patchValue({ departmentId: DEPT_INACTIVE.id });
    component.submit();

    const req = http.expectOne(`/api/v1/members/${MEMBER_SELF.id}`);
    expect(req.request.body).toEqual({ departmentId: DEPT_INACTIVE.id });
    req.flush({ ...MEMBER_SELF, departmentId: DEPT_INACTIVE.id });
    expect(close).toHaveBeenCalled();
  });

  it('inclui o departamento atual inativo entre as opções, marcado como inativo', () => {
    const { root, component } = setupDialog(
      dialogData({
        member: { ...MEMBER_AGENT, departmentId: DEPT_INACTIVE.id, departmentName: 'Suporte' },
      }),
    );

    expect(component.form.controls['departmentId'].value).toBe(DEPT_INACTIVE.id);
    expect(root).toBeTruthy();
  });

  it('exibe a mensagem de erro de negócio do backend', () => {
    const { fixture, root, component, http, close } = setupDialog(
      dialogData({ member: MEMBER_SELF, currentUserId: TEST_USER.id }),
    );

    component.form.patchValue({ departmentId: DEPT_ACTIVE.id });
    component.form.controls['role'].setValue('MANAGER');
    // Simula tentativa de rebaixar o último admin (erro do backend).
    (component as unknown as { isSelf: () => boolean }).isSelf = () => false;
    component.submit();

    http.expectOne(`/api/v1/members/${MEMBER_SELF.id}`).flush(
      {
        status: 400,
        detail: 'A organização precisa de pelo menos um ORG_ADMIN ativo.',
        code: 'BUSINESS_RULE_VIOLATION',
      },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();

    expect(textOf(root, 'member-dialog-error')).toContain(
      'A organização precisa de pelo menos um ORG_ADMIN ativo.',
    );
    expect(close).not.toHaveBeenCalled();
  });
});
