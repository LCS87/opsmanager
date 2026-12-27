import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { FormGroup } from '@angular/forms';
import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialog, MatDialogRef } from '@angular/material/dialog';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { signIn } from '../../../../testing/auth-testing';
import { byTestId, queryByTestId, setInputValue, textOf } from '../../../../testing/dom';
import { AuthService } from '../../../core/auth/auth.service';
import { Department, Role } from '../../../core/models/api.models';
import { NotificationService } from '../../../core/notifications/notification.service';
import { ConfirmDialog, ConfirmDialogData } from '../../../shared/ui/confirm-dialog';
import { DepartmentFormDialog, DepartmentFormDialogData } from './department-form-dialog';
import { Departments } from './departments';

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
  createdAt: '2026-02-10T09:00:00Z',
  updatedAt: '2026-02-15T09:00:00Z',
};

function departmentsRequest(http: HttpTestingController) {
  return http.expectOne((req) => req.url === '/api/v1/departments');
}

function flushInitialLoad(
  http: HttpTestingController,
  list: Department[] = [DEPT_ACTIVE, DEPT_INACTIVE],
) {
  const req = departmentsRequest(http);
  expect(req.request.method).toBe('GET');
  req.flush(list);
}

interface DepartmentsInternals {
  filterForm: FormGroup;
  applyFilters(): void;
  clearFilters(): void;
  openCreate(): void;
  openRename(department: Department): void;
  deactivate(department: Department): void;
  reactivate(department: Department): void;
}

function setupDepartments(role: Role = 'ORG_ADMIN', closedResults: unknown[] = []) {
  TestBed.configureTestingModule({
    imports: [Departments],
    providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
  });
  const http = TestBed.inject(HttpTestingController);
  const auth = TestBed.inject(AuthService);
  signIn(http, auth, { role });
  const openSpy = vi.spyOn(MatDialog.prototype, 'open').mockImplementation(() => {
    const result = closedResults.length > 0 ? closedResults.shift() : undefined;
    return {
      afterClosed: () => of(result),
    } as unknown as ReturnType<MatDialog['open']>;
  });
  const fixture = TestBed.createComponent(Departments);
  fixture.detectChanges();
  return {
    fixture,
    root: fixture.nativeElement as HTMLElement,
    component: fixture.componentInstance as unknown as DepartmentsInternals,
    http,
    openSpy,
    notifications: TestBed.inject(NotificationService),
  };
}

afterEach(() => {
  vi.restoreAllMocks();
});

describe('Departments', () => {
  it('ORG_ADMIN vê criação, renomeação, exclusão e reativação', () => {
    const { fixture, root, http } = setupDepartments('ORG_ADMIN');
    flushInitialLoad(http);
    fixture.detectChanges();

    const text = root.textContent ?? '';
    expect(text).toContain('Operações');
    expect(text).toContain('Suporte');
    expect(text).toContain('Ativo');
    expect(text).toContain('Inativo');
    expect(queryByTestId(root, 'new-department-button')).not.toBeNull();
    expect(root.querySelectorAll('[data-testid="rename-department-button"]')).toHaveLength(2);
    expect(root.querySelectorAll('[data-testid="delete-department-button"]')).toHaveLength(1);
    expect(root.querySelectorAll('[data-testid="reactivate-department-button"]')).toHaveLength(1);
    expect(text).toContain('Ações');
  });

  it('AGENT apenas consulta: sem botão de criação e sem coluna de ações', () => {
    const { fixture, root, http } = setupDepartments('AGENT');
    flushInitialLoad(http);
    fixture.detectChanges();

    expect(queryByTestId(root, 'new-department-button')).toBeNull();
    expect(queryByTestId(root, 'rename-department-button')).toBeNull();
    expect(queryByTestId(root, 'delete-department-button')).toBeNull();
    expect(root.textContent).not.toContain('Ações');
    expect(root.textContent).toContain('Operações');
  });

  it('MANAGER pode criar, mas não renomear/excluir/reativar', () => {
    const { fixture, root, http, component, openSpy } = setupDepartments('MANAGER');
    flushInitialLoad(http);
    fixture.detectChanges();

    expect(queryByTestId(root, 'new-department-button')).not.toBeNull();
    expect(root.querySelectorAll('[data-testid="rename-department-button"]')).toHaveLength(0);
    expect(queryByTestId(root, 'delete-department-button')).toBeNull();
    expect(queryByTestId(root, 'reactivate-department-button')).toBeNull();

    component.openRename(DEPT_ACTIVE);
    component.deactivate(DEPT_ACTIVE);
    component.reactivate(DEPT_INACTIVE);
    expect(openSpy).not.toHaveBeenCalled();
    http.expectNone((req) => req.method !== 'GET');
  });

  it('aplica e limpa filtros de busca e situação', () => {
    const { http, component } = setupDepartments('ORG_ADMIN');
    flushInitialLoad(http);

    component.filterForm.patchValue({ q: '  sup  ', active: 'false' });
    component.applyFilters();
    const filtered = departmentsRequest(http);
    expect(filtered.request.params.get('q')).toBe('sup');
    expect(filtered.request.params.get('active')).toBe('false');
    filtered.flush([DEPT_INACTIVE]);

    component.clearFilters();
    const cleared = departmentsRequest(http);
    expect(cleared.request.params.has('q')).toBe(false);
    expect(cleared.request.params.has('active')).toBe(false);
    cleared.flush([DEPT_ACTIVE, DEPT_INACTIVE]);
  });

  it('exibe estado vazio', () => {
    const { fixture, root, http } = setupDepartments('ORG_ADMIN');
    flushInitialLoad(http, []);
    fixture.detectChanges();

    expect(textOf(root, 'departments-empty')).toContain('Nenhum departamento encontrado');
  });

  it('cria departamento pelo diálogo, notifica e recarrega', () => {
    const created: Department = { ...DEPT_ACTIVE, id: 'dept-3', name: 'Financeiro' };
    const { http, component, openSpy, notifications } = setupDepartments('MANAGER', [created]);
    flushInitialLoad(http);

    component.openCreate();

    const [dialogComponent, config] = openSpy.mock.calls[0] as unknown as [
      unknown,
      { data: DepartmentFormDialogData },
    ];
    expect(dialogComponent).toBe(DepartmentFormDialog);
    expect(config.data).toEqual({ mode: 'create' });
    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Departamento criado com sucesso.',
    );
    departmentsRequest(http).flush([DEPT_ACTIVE, created]);
  });

  it('renomeia departamento e recarrega', () => {
    const updated = { ...DEPT_ACTIVE, name: 'Operações e Logística' };
    const { http, component, openSpy, notifications } = setupDepartments('ORG_ADMIN', [updated]);
    flushInitialLoad(http);

    component.openRename(DEPT_ACTIVE);

    const [dialogComponent, config] = openSpy.mock.calls[0] as unknown as [
      unknown,
      { data: DepartmentFormDialogData },
    ];
    expect(dialogComponent).toBe(DepartmentFormDialog);
    expect(config.data).toEqual({ mode: 'rename', department: DEPT_ACTIVE });
    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Departamento atualizado com sucesso.',
    );
    departmentsRequest(http).flush([updated, DEPT_INACTIVE]);
  });

  it('desativa departamento após confirmação e recarrega', () => {
    const { http, component, openSpy, notifications } = setupDepartments('ORG_ADMIN', [true]);
    flushInitialLoad(http);

    component.deactivate(DEPT_ACTIVE);

    const [dialogComponent, config] = openSpy.mock.calls[0] as unknown as [
      unknown,
      { data: ConfirmDialogData },
    ];
    expect(dialogComponent).toBe(ConfirmDialog);
    expect(config.data.title).toBe('Excluir departamento');
    expect(config.data.message).toContain('Operações');
    expect(config.data.confirmLabel).toBe('Excluir');
    expect(config.data.destructive).toBe(true);

    const deleteReq = http.expectOne('/api/v1/departments/dept-1');
    expect(deleteReq.request.method).toBe('DELETE');
    deleteReq.flush(null, { status: 204, statusText: 'No Content' });

    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Departamento excluído com sucesso.',
    );
    departmentsRequest(http).flush([{ ...DEPT_ACTIVE, active: false }, DEPT_INACTIVE]);
  });

  it('não desativa quando a confirmação é cancelada', () => {
    const { http, component, notifications } = setupDepartments('ORG_ADMIN', [false]);
    flushInitialLoad(http);

    component.deactivate(DEPT_ACTIVE);

    http.expectNone('/api/v1/departments/dept-1');
    expect(notifications.notifications()).toEqual([]);
  });

  it('recarrega sem notificar sucesso quando a exclusão falha (membros ativos vinculados)', () => {
    const { http, component, notifications } = setupDepartments('ORG_ADMIN', [true]);
    flushInitialLoad(http);

    component.deactivate(DEPT_ACTIVE);

    http.expectOne('/api/v1/departments/dept-1').flush(
      {
        detail: 'Não é possível excluir um departamento com membros ativos.',
        code: 'BUSINESS_RULE_VIOLATION',
      },
      { status: 409, statusText: 'Conflict' },
    );

    expect(notifications.notifications().map((n) => n.message)).not.toContain(
      'Departamento excluído com sucesso.',
    );
    departmentsRequest(http).flush([DEPT_ACTIVE, DEPT_INACTIVE]);
  });

  it('reativa departamento inativo', () => {
    const reactivated = { ...DEPT_INACTIVE, active: true };
    const { http, component, notifications } = setupDepartments('ORG_ADMIN');
    flushInitialLoad(http);

    component.reactivate(DEPT_INACTIVE);

    const req = http.expectOne('/api/v1/departments/dept-2');
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ active: true });
    req.flush(reactivated);

    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Departamento reativado com sucesso.',
    );
    departmentsRequest(http).flush([DEPT_ACTIVE, reactivated]);
  });
});

interface DepartmentDialogInternals {
  form: FormGroup;
  submit(): void;
}

function setupDialog(data: DepartmentFormDialogData) {
  const close = vi.fn();
  TestBed.configureTestingModule({
    imports: [DepartmentFormDialog],
    providers: [
      provideHttpClient(),
      provideHttpClientTesting(),
      { provide: MAT_DIALOG_DATA, useValue: data },
      { provide: MatDialogRef, useValue: { close } },
    ],
  });
  const fixture = TestBed.createComponent(DepartmentFormDialog);
  fixture.detectChanges();
  return {
    fixture,
    root: fixture.nativeElement as HTMLElement,
    component: fixture.componentInstance as unknown as DepartmentDialogInternals,
    http: TestBed.inject(HttpTestingController),
    close,
  };
}

describe('DepartmentFormDialog', () => {
  it('cria departamento com nome normalizado (trim)', () => {
    const created = { ...DEPT_ACTIVE, id: 'dept-9', name: 'Financeiro' };
    const { root, component, http, close } = setupDialog({ mode: 'create' });

    setInputValue(root, 'department-name-input', '  Financeiro  ');
    component.submit();

    const req = http.expectOne('/api/v1/departments');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ name: 'Financeiro' });
    req.flush(created);

    expect(close).toHaveBeenCalledWith(created);
  });

  it('não envia nome vazio e exibe validação', () => {
    const { fixture, root, component, http } = setupDialog({ mode: 'create' });

    setInputValue(root, 'department-name-input', '   ');
    component.submit();
    fixture.detectChanges();

    expect(root.textContent).toContain('Informe o nome do departamento.');
    http.expectNone('/api/v1/departments');
  });

  it('renomeia departamento existente pré-preenchendo o nome atual', () => {
    const updated = { ...DEPT_ACTIVE, name: 'Suporte N1' };
    const { fixture, root, component, http, close } = setupDialog({
      mode: 'rename',
      department: DEPT_ACTIVE,
    });
    expect(byTestId<HTMLInputElement>(root, 'department-name-input').value).toBe('Operações');
    expect(root.textContent).toContain('Renomear departamento');

    setInputValue(root, 'department-name-input', 'Suporte N1');
    fixture.detectChanges();
    component.submit();

    const req = http.expectOne('/api/v1/departments/dept-1');
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ name: 'Suporte N1' });
    req.flush(updated);

    expect(close).toHaveBeenCalledWith(updated);
  });

  it('exibe no banner o conflito de nome duplicado', () => {
    const { fixture, root, component, http, close } = setupDialog({ mode: 'create' });
    setInputValue(root, 'department-name-input', 'operações');
    component.submit();

    http
      .expectOne('/api/v1/departments')
      .flush(
        { detail: 'Já existe um departamento com este nome.', code: 'CONFLICT' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();

    expect(textOf(root, 'department-dialog-error')).toContain(
      'Já existe um departamento com este nome.',
    );
    expect(close).not.toHaveBeenCalled();
  });

  it('mapeia erro de validação do backend para o campo nome', () => {
    const { fixture, root, component, http } = setupDialog({ mode: 'create' });
    setInputValue(root, 'department-name-input', 'Operações');
    component.submit();

    http.expectOne('/api/v1/departments').flush(
      {
        status: 400,
        detail: 'Um ou mais campos estão inválidos.',
        code: 'VALIDATION_ERROR',
        errors: [{ field: 'name', message: 'Nome inválido.' }],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();

    expect(root.textContent).toContain('Nome inválido.');
    expect(queryByTestId(root, 'department-dialog-error')).toBeNull();
  });
});
