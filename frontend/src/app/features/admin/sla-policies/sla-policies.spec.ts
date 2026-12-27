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
import { Priority, Role, SlaPolicy } from '../../../core/models/api.models';
import { NotificationService } from '../../../core/notifications/notification.service';
import { SlaEditDialog, SlaEditDialogData } from './sla-edit-dialog';
import { SlaPolicies } from './sla-policies';

function policy(
  priority: Priority,
  responseMinutes: number,
  resolutionMinutes: number,
  updatedBy: string | null = null,
): SlaPolicy {
  return {
    priority,
    responseMinutes,
    resolutionMinutes,
    updatedAt: '2026-12-20T10:00:00Z',
    updatedBy,
  };
}

const CRITICAL = policy('CRITICAL', 15, 120, 'user-admin');
const HIGH = policy('HIGH', 60, 240);
const MEDIUM = policy('MEDIUM', 120, 480);
const LOW = policy('LOW', 480, 1440);

function slaRequest(http: HttpTestingController) {
  return http.expectOne('/api/v1/organization/sla-policies');
}

interface SlaInternals {
  openEdit(policy: SlaPolicy): void;
  load(): void;
}

function setup(role: Role = 'ORG_ADMIN', closedResults: unknown[] = []) {
  TestBed.configureTestingModule({
    imports: [SlaPolicies],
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
  const fixture = TestBed.createComponent(SlaPolicies);
  fixture.detectChanges();
  return {
    fixture,
    root: fixture.nativeElement as HTMLElement,
    component: fixture.componentInstance as unknown as SlaInternals,
    http,
    openSpy,
    notifications: TestBed.inject(NotificationService),
  };
}

afterEach(() => {
  vi.restoreAllMocks();
});

describe('SlaPolicies', () => {
  it('ordena as políticas por prioridade e formata prazos e origem', () => {
    const { fixture, root, http } = setup('ORG_ADMIN');
    slaRequest(http).flush([LOW, CRITICAL, MEDIUM, HIGH]);
    fixture.detectChanges();

    const cards = Array.from(root.querySelectorAll('[data-testid^="sla-card-"]'));
    expect(cards.map((card) => card.getAttribute('data-testid'))).toEqual([
      'sla-card-CRITICAL',
      'sla-card-HIGH',
      'sla-card-MEDIUM',
      'sla-card-LOW',
    ]);

    const critical = byTestId(root, 'sla-card-CRITICAL');
    expect(critical.textContent).toContain('Crítica');
    expect(critical.textContent).toContain('Personalizada');
    expect(byTestId(critical, 'sla-response').textContent?.trim()).toBe('15 min');
    expect(byTestId(critical, 'sla-resolution').textContent?.trim()).toBe('2 h');

    const high = byTestId(root, 'sla-card-HIGH');
    expect(high.textContent).toContain('Alta');
    expect(high.textContent).toContain('Padrão do sistema');
    expect(byTestId(high, 'sla-response').textContent?.trim()).toBe('1 h');
    expect(byTestId(high, 'sla-resolution').textContent?.trim()).toBe('4 h');

    expect(byTestId(root, 'sla-card-LOW').textContent).toContain('1 d');
    expect(root.querySelectorAll('[data-testid="edit-sla-button"]')).toHaveLength(4);
  });

  it('AGENT consulta sem botões de edição e não abre o diálogo', () => {
    const { fixture, root, http, component, openSpy } = setup('AGENT');
    slaRequest(http).flush([LOW, CRITICAL, MEDIUM, HIGH]);
    fixture.detectChanges();

    expect(root.querySelectorAll('[data-testid="edit-sla-button"]')).toHaveLength(0);
    expect(root.textContent).toContain('Crítica');

    component.openEdit(HIGH);
    expect(openSpy).not.toHaveBeenCalled();
  });

  it('MANAGER pode editar políticas de SLA', () => {
    const { fixture, root, http } = setup('MANAGER');
    slaRequest(http).flush([LOW, CRITICAL, MEDIUM, HIGH]);
    fixture.detectChanges();

    expect(root.querySelectorAll('[data-testid="edit-sla-button"]')).toHaveLength(4);
  });

  it('abre edição, notifica e recarrega quando a política é atualizada', () => {
    const updated = { ...HIGH, responseMinutes: 30, updatedBy: 'user-admin' };
    const { http, component, openSpy, notifications } = setup('ORG_ADMIN', [updated]);
    slaRequest(http).flush([HIGH]);

    component.openEdit(HIGH);

    const [dialogComponent, config] = openSpy.mock.calls[0] as unknown as [
      unknown,
      { data: SlaEditDialogData },
    ];
    expect(dialogComponent).toBe(SlaEditDialog);
    expect(config.data).toEqual({ policy: HIGH });
    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Política de SLA atualizada com sucesso.',
    );
    slaRequest(http).flush([updated]);
  });

  it('não recarrega nem notifica quando o diálogo é fechado sem salvar', () => {
    const { http, component, notifications } = setup('ORG_ADMIN', [null]);
    slaRequest(http).flush([HIGH]);

    component.openEdit(HIGH);

    http.expectNone('/api/v1/organization/sla-policies');
    expect(notifications.notifications()).toEqual([]);
  });

  it('exibe erro de carregamento e permite tentar novamente', () => {
    const { fixture, root, http, component } = setup('ORG_ADMIN');
    slaRequest(http).flush(
      { detail: 'Não foi possível carregar as políticas.' },
      { status: 500, statusText: 'Error' },
    );
    fixture.detectChanges();

    expect(root.textContent).toContain('Não foi possível carregar as políticas.');
    component.load();
    slaRequest(http).flush([HIGH]);
    fixture.detectChanges();

    expect(queryByTestId(root, 'sla-card-HIGH')).not.toBeNull();
    expect(root.textContent).not.toContain('Não foi possível carregar as políticas.');
  });
});

interface SlaDialogInternals {
  form: FormGroup;
  submit(): void;
}

function setupDialog(policyData: SlaPolicy = HIGH) {
  const close = vi.fn();
  TestBed.configureTestingModule({
    imports: [SlaEditDialog],
    providers: [
      provideHttpClient(),
      provideHttpClientTesting(),
      { provide: MAT_DIALOG_DATA, useValue: { policy: policyData } },
      { provide: MatDialogRef, useValue: { close } },
    ],
  });
  const fixture = TestBed.createComponent(SlaEditDialog);
  fixture.detectChanges();
  return {
    fixture,
    root: fixture.nativeElement as HTMLElement,
    component: fixture.componentInstance as unknown as SlaDialogInternals,
    http: TestBed.inject(HttpTestingController),
    close,
  };
}

describe('SlaEditDialog', () => {
  it('preenche os prazos atuais e exibe o título e as pré-visualizações', () => {
    const { root } = setupDialog();

    expect(root.textContent).toContain('Política de SLA — Alta');
    expect(byTestId<HTMLInputElement>(root, 'sla-response-input').value).toBe('60');
    expect(byTestId<HTMLInputElement>(root, 'sla-resolution-input').value).toBe('240');
    expect(root.textContent).toContain('Equivale a 1 h.');
    expect(root.textContent).toContain('Equivale a 4 h.');
  });

  it('atualiza as pré-visualizações ao digitar', () => {
    const { fixture, root } = setupDialog();
    setInputValue(root, 'sla-response-input', '45');
    setInputValue(root, 'sla-resolution-input', '150');
    fixture.detectChanges();

    expect(root.textContent).toContain('Equivale a 45 min.');
    expect(root.textContent).toContain('Equivale a 2 h 30 min.');
  });

  it('impede resolução menor que a resposta', () => {
    const { fixture, root, component, http } = setupDialog();

    setInputValue(root, 'sla-response-input', '120');
    setInputValue(root, 'sla-resolution-input', '60');
    fixture.detectChanges();
    component.submit();
    fixture.detectChanges();

    expect(root.textContent).toContain(
      'O prazo de resolução deve ser maior ou igual ao de resposta.',
    );
    http.expectNone('/api/v1/organization/sla-policies/HIGH');
  });

  it('salva os prazos via PUT e fecha com a política atualizada', () => {
    const updated = policy('HIGH', 30, 180, 'user-admin');
    const { fixture, root, component, http, close } = setupDialog();

    setInputValue(root, 'sla-response-input', '30');
    setInputValue(root, 'sla-resolution-input', '180');
    fixture.detectChanges();
    component.submit();

    const req = http.expectOne('/api/v1/organization/sla-policies/HIGH');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ responseMinutes: 30, resolutionMinutes: 180 });
    req.flush(updated);

    expect(close).toHaveBeenCalledWith(updated);
  });

  it('exibe a mensagem de erro de negócio do backend', () => {
    const { fixture, root, component, http, close } = setupDialog();
    component.submit();

    http.expectOne('/api/v1/organization/sla-policies/HIGH').flush(
      {
        status: 400,
        detail: 'O prazo de resolução deve ser maior ou igual ao de resposta.',
        code: 'BUSINESS_RULE_VIOLATION',
      },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();

    expect(textOf(root, 'sla-dialog-error')).toContain(
      'O prazo de resolução deve ser maior ou igual ao de resposta.',
    );
    expect(close).not.toHaveBeenCalled();
  });

  it('mapeia erro de validação do backend para o campo correspondente', () => {
    const { fixture, root, component, http } = setupDialog();
    component.submit();

    http.expectOne('/api/v1/organization/sla-policies/HIGH').flush(
      {
        status: 400,
        detail: 'Um ou mais campos estão inválidos.',
        code: 'VALIDATION_ERROR',
        errors: [{ field: 'responseMinutes', message: 'Deve ser múltiplo de 5.' }],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();

    expect(root.textContent).toContain('Deve ser múltiplo de 5.');
    expect(queryByTestId(root, 'sla-dialog-error')).toBeNull();
  });
});
