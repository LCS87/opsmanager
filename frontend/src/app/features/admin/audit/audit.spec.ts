import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { FormGroup } from '@angular/forms';
import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialog, MatDialogRef } from '@angular/material/dialog';
import { PageEvent } from '@angular/material/paginator';
import { provideRouter } from '@angular/router';
import { TEST_ORG, TEST_USER, pageOf, signIn } from '../../../../testing/auth-testing';
import { byTestId, queryByTestId, setInputValue, textOf } from '../../../../testing/dom';
import { AuthService } from '../../../core/auth/auth.service';
import { AuditLogDetail, AuditLogSummary } from '../../../core/models/api.models';
import { AuditDetailDialog, AuditDetailDialogData } from './audit-detail-dialog';
import { AuditLogs } from './audit';

const LOG_1: AuditLogSummary = {
  id: 42,
  actorId: TEST_USER.id,
  actorEmail: 'ana@example.com',
  action: 'MEMBER_ROLE_CHANGED',
  entityType: 'Membership',
  entityId: 'membership-2',
  summary: 'Papel alterado de AGENT para MANAGER',
  occurredAt: '2026-12-26T10:00:00Z',
};

const LOG_2: AuditLogSummary = {
  id: 43,
  actorId: null,
  actorEmail: null,
  action: 'LOGIN_FAILED',
  entityType: 'User',
  entityId: null,
  summary: null,
  occurredAt: '2026-12-26T11:00:00Z',
};

const DETAIL: AuditLogDetail = {
  ...LOG_1,
  organizationId: TEST_ORG.id,
  beforeState: { role: 'AGENT', departmentId: null },
  afterState: { role: 'MANAGER', departmentId: 'dept-1' },
  ipAddress: '203.0.113.10',
  userAgent: 'Vitest/5.0',
  correlationId: 'corr-123',
};

function auditRequest(http: HttpTestingController) {
  return http.expectOne((req) => req.url === '/api/v1/audit-logs');
}

interface AuditInternals {
  filterForm: FormGroup;
  applyFilters(): void;
  clearFilters(): void;
  onPage(event: PageEvent): void;
  openDetail(log: AuditLogSummary): void;
}

function setupAudit() {
  TestBed.configureTestingModule({
    imports: [AuditLogs],
    providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
  });
  const http = TestBed.inject(HttpTestingController);
  const auth = TestBed.inject(AuthService);
  signIn(http, auth);
  const openSpy = vi.spyOn(MatDialog.prototype, 'open').mockReturnValue({
    afterClosed: () => undefined,
  } as unknown as ReturnType<MatDialog['open']>);
  const fixture = TestBed.createComponent(AuditLogs);
  fixture.detectChanges();
  return {
    fixture,
    root: fixture.nativeElement as HTMLElement,
    component: fixture.componentInstance as unknown as AuditInternals,
    http,
    openSpy,
  };
}

afterEach(() => {
  vi.restoreAllMocks();
});

describe('AuditLogs', () => {
  it('carrega a primeira página e renderiza os registros', () => {
    const { fixture, root, http } = setupAudit();

    const req = auditRequest(http);
    expect(req.request.params.get('page')).toBe('0');
    expect(req.request.params.get('size')).toBe('20');
    expect(req.request.params.has('action')).toBe(false);
    expect(req.request.params.has('entityType')).toBe(false);
    expect(req.request.params.has('entityId')).toBe(false);
    expect(req.request.params.has('from')).toBe(false);
    expect(req.request.params.has('to')).toBe(false);
    req.flush(pageOf([LOG_1, LOG_2], 0, 20, 2));
    fixture.detectChanges();

    const text = root.textContent ?? '';
    expect(text).toContain('MEMBER_ROLE_CHANGED');
    expect(text).toContain('ana@example.com');
    expect(text).toContain('Membership');
    expect(text).toContain('membership-2');
    expect(text).toContain('Papel alterado de AGENT para MANAGER');
    expect(text).toContain('LOGIN_FAILED');
    expect(root.querySelectorAll('[data-testid="audit-detail-button"]')).toHaveLength(2);
  });

  it('exibe estado vazio quando não há registros', () => {
    const { fixture, root, http } = setupAudit();
    auditRequest(http).flush(pageOf([], 0, 20, 0));
    fixture.detectChanges();

    expect(textOf(root, 'audit-empty')).toContain('Nenhum registro encontrado');
  });

  it('envia filtros normalizados, converte datas para ISO e volta à primeira página', () => {
    const { fixture, root, http, component } = setupAudit();
    auditRequest(http).flush(pageOf([LOG_1], 0, 20, 1));
    fixture.detectChanges();

    setInputValue(root, 'audit-action-input', '  MEMBER_ROLE_CHANGED  ');
    setInputValue(root, 'audit-entity-type-input', '  Membership  ');
    setInputValue(root, 'audit-entity-id-input', '  membership-2  ');
    setInputValue(root, 'audit-from-input', '2026-12-01T10:00');
    setInputValue(root, 'audit-to-input', '2026-12-02T10:00');
    fixture.detectChanges();
    component.applyFilters();

    const req = auditRequest(http);
    expect(req.request.params.get('action')).toBe('MEMBER_ROLE_CHANGED');
    expect(req.request.params.get('entityType')).toBe('Membership');
    expect(req.request.params.get('entityId')).toBe('membership-2');
    expect(req.request.params.get('from')).toBe(new Date('2026-12-01T10:00').toISOString());
    expect(req.request.params.get('to')).toBe(new Date('2026-12-02T10:00').toISOString());
    expect(req.request.params.get('page')).toBe('0');
    expect(req.request.params.get('size')).toBe('20');
    req.flush(pageOf([LOG_1], 0, 20, 1));

    component.clearFilters();
    const cleared = auditRequest(http);
    expect(cleared.request.params.has('action')).toBe(false);
    expect(cleared.request.params.has('entityType')).toBe(false);
    expect(cleared.request.params.has('entityId')).toBe(false);
    expect(cleared.request.params.has('from')).toBe(false);
    expect(cleared.request.params.has('to')).toBe(false);
    cleared.flush(pageOf([LOG_1, LOG_2], 0, 20, 2));
  });

  it('rejeita período com data inicial posterior à final sem chamar a API', () => {
    const { fixture, root, http, component } = setupAudit();
    auditRequest(http).flush(pageOf([LOG_1], 0, 20, 1));
    fixture.detectChanges();

    setInputValue(root, 'audit-from-input', '2026-12-05T10:00');
    setInputValue(root, 'audit-to-input', '2026-12-01T10:00');
    fixture.detectChanges();
    component.applyFilters();
    fixture.detectChanges();

    expect(textOf(root, 'audit-filter-error')).toContain(
      'A data inicial deve ser anterior ou igual à data final.',
    );
    http.expectNone((req) => req.url === '/api/v1/audit-logs');
  });

  it('aplica a paginação mantendo o tamanho de página ao filtrar', () => {
    const { http, component } = setupAudit();
    auditRequest(http).flush(pageOf([LOG_1, LOG_2], 0, 20, 2));

    component.onPage({ pageIndex: 2, pageSize: 50, length: 120, previousPageIndex: 0 });
    const paged = auditRequest(http);
    expect(paged.request.params.get('page')).toBe('2');
    expect(paged.request.params.get('size')).toBe('50');
    paged.flush(pageOf([LOG_1], 2, 50, 101));

    component.filterForm.controls['action'].setValue('MEMBER_ROLE_CHANGED');
    component.applyFilters();
    const filtered = auditRequest(http);
    expect(filtered.request.params.get('page')).toBe('0');
    expect(filtered.request.params.get('size')).toBe('50');
    expect(filtered.request.params.get('action')).toBe('MEMBER_ROLE_CHANGED');
    filtered.flush(pageOf([LOG_1], 0, 50, 1));
  });

  it('abre o detalhe do registro selecionado', () => {
    const { http, component, openSpy } = setupAudit();
    auditRequest(http).flush(pageOf([LOG_1, LOG_2], 0, 20, 2));

    component.openDetail(LOG_1);

    expect(openSpy).toHaveBeenCalledTimes(1);
    const [dialogComponent, config] = openSpy.mock.calls[0] as unknown as [
      unknown,
      { data: AuditDetailDialogData },
    ];
    expect(dialogComponent).toBe(AuditDetailDialog);
    expect(config.data).toEqual({ auditLogId: 42 });
  });
});

function setupDetail(data: AuditDetailDialogData = { auditLogId: 42 }) {
  TestBed.configureTestingModule({
    imports: [AuditDetailDialog],
    providers: [
      provideHttpClient(),
      provideHttpClientTesting(),
      { provide: MAT_DIALOG_DATA, useValue: data },
      { provide: MatDialogRef, useValue: { close: vi.fn() } },
    ],
  });
  const fixture = TestBed.createComponent(AuditDetailDialog);
  fixture.detectChanges();
  return {
    fixture,
    root: fixture.nativeElement as HTMLElement,
    http: TestBed.inject(HttpTestingController),
  };
}

describe('AuditDetailDialog', () => {
  it('carrega e exibe metadados e estados before/after formatados', () => {
    const { fixture, root, http } = setupDetail();

    const req = http.expectOne('/api/v1/audit-logs/42');
    expect(req.request.method).toBe('GET');
    req.flush(DETAIL);
    fixture.detectChanges();

    const text = root.textContent ?? '';
    expect(text).toContain('MEMBER_ROLE_CHANGED');
    expect(text).toContain('ana@example.com');
    expect(text).toContain('Membership');
    expect(text).toContain('membership-2');
    expect(text).toContain('Papel alterado de AGENT para MANAGER');
    expect(text).toContain('203.0.113.10');
    expect(text).toContain('corr-123');
    expect(text).toContain('Vitest/5.0');

    expect(byTestId(root, 'audit-before').textContent).toBe(
      JSON.stringify(DETAIL.beforeState, null, 2),
    );
    expect(byTestId(root, 'audit-after').textContent).toBe(
      JSON.stringify(DETAIL.afterState, null, 2),
    );
  });

  it('mostra travessão quando não há estados ou metadados opcionais', () => {
    const { fixture, root, http } = setupDetail();
    http.expectOne('/api/v1/audit-logs/42').flush({
      ...DETAIL,
      beforeState: null,
      afterState: null,
      ipAddress: null,
      userAgent: null,
      correlationId: null,
    });
    fixture.detectChanges();

    expect(byTestId(root, 'audit-before').textContent).toBe('—');
    expect(byTestId(root, 'audit-after').textContent).toBe('—');
    expect(root.textContent).toContain('—');
  });

  it('exibe erro com opção de tentar novamente', () => {
    const { fixture, root, http } = setupDetail();

    http
      .expectOne('/api/v1/audit-logs/42')
      .flush(
        { detail: 'Registro de auditoria não encontrado.' },
        { status: 404, statusText: 'Not Found' },
      );
    fixture.detectChanges();

    expect(root.textContent).toContain('Registro de auditoria não encontrado.');
    const retry = Array.from(root.querySelectorAll('button')).find((button) =>
      button.textContent?.includes('Tentar novamente'),
    );
    expect(retry).toBeDefined();
    retry?.click();

    http.expectOne('/api/v1/audit-logs/42').flush(DETAIL);
    fixture.detectChanges();

    expect(queryByTestId(root, 'audit-before')).not.toBeNull();
    expect(root.textContent).not.toContain('Registro de auditoria não encontrado.');
  });
});
