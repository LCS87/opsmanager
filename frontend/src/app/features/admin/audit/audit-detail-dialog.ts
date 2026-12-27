import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { finalize } from 'rxjs';
import { AdminApiService } from '../../../core/api/admin-api.service';
import { normalizeProblem } from '../../../core/http/problem-detail';
import { AuditLogDetail } from '../../../core/models/api.models';
import { formatDateTime } from '../../../shared/utils/date';

export interface AuditDetailDialogData {
  auditLogId: number;
}

/** Detalhe de um registro de auditoria com estados before/after e metadados da requisição. */
@Component({
  selector: 'app-audit-detail-dialog',
  imports: [MatDialogModule, MatButtonModule, MatIconModule, MatProgressSpinnerModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h2 mat-dialog-title>Detalhe da auditoria</h2>
    <mat-dialog-content>
      @if (loading()) {
        <div class="loading-row" role="status">
          <mat-spinner diameter="28" aria-hidden="true" />
          <span>Carregando registro...</span>
        </div>
      } @else if (error(); as message) {
        <div class="banner banner--error" role="alert">
          <mat-icon aria-hidden="true">error</mat-icon>
          <span>{{ message }}</span>
          <button matButton type="button" (click)="load()">Tentar novamente</button>
        </div>
      } @else if (detail(); as log) {
        <dl class="meta">
          <div>
            <dt>Ação</dt>
            <dd>
              <span class="action-code">{{ log.action }}</span>
            </dd>
          </div>
          <div>
            <dt>Data/hora</dt>
            <dd>{{ formatDateTime(log.occurredAt) }}</dd>
          </div>
          <div>
            <dt>Ator</dt>
            <dd>
              {{ log.actorEmail || '—' }}
              @if (log.actorId) {
                <span class="sub">ID {{ log.actorId }}</span>
              }
            </dd>
          </div>
          <div>
            <dt>Entidade</dt>
            <dd>
              {{ log.entityType }}
              @if (log.entityId) {
                <span class="sub">ID {{ log.entityId }}</span>
              }
            </dd>
          </div>
          @if (log.summary) {
            <div class="meta__wide">
              <dt>Resumo</dt>
              <dd>{{ log.summary }}</dd>
            </div>
          }
          <div>
            <dt>Endereço IP</dt>
            <dd>{{ log.ipAddress || '—' }}</dd>
          </div>
          <div>
            <dt>Correlation ID</dt>
            <dd class="mono">{{ log.correlationId || '—' }}</dd>
          </div>
          <div class="meta__wide">
            <dt>User-Agent</dt>
            <dd class="mono">{{ log.userAgent || '—' }}</dd>
          </div>
        </dl>

        <section class="state-block" aria-label="Estados do registro">
          <div>
            <h3>Estado anterior</h3>
            <pre data-testid="audit-before">{{ pretty(log.beforeState) }}</pre>
          </div>
          <div>
            <h3>Estado posterior</h3>
            <pre data-testid="audit-after">{{ pretty(log.afterState) }}</pre>
          </div>
        </section>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button matButton="filled" type="button" mat-dialog-close>Fechar</button>
    </mat-dialog-actions>
  `,
  styles: `
    .meta {
      margin: 0 0 1rem;
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(13rem, 1fr));
      gap: 0.75rem 1rem;

      dt {
        font: var(--mat-sys-label-medium);
        color: var(--mat-sys-on-surface-variant);
      }

      dd {
        margin: 0.125rem 0 0;
        font: var(--mat-sys-body-medium);
        overflow-wrap: anywhere;
      }

      &__wide {
        grid-column: 1 / -1;
      }
    }

    .sub {
      display: block;
      color: var(--mat-sys-on-surface-variant);
      font: var(--mat-sys-body-small);
    }

    .action-code {
      font-family: 'Roboto Mono', ui-monospace, monospace;
      font-size: 0.85em;
      background: var(--mat-sys-surface-variant);
      padding: 0.0625rem 0.375rem;
      border-radius: 0.375rem;
    }

    .mono {
      font-family: 'Roboto Mono', ui-monospace, monospace;
      font-size: 0.8rem;
    }

    .state-block {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(16rem, 1fr));
      gap: 0.75rem;

      h3 {
        margin: 0 0 0.375rem;
        font: var(--mat-sys-title-small);
      }

      pre {
        margin: 0;
        padding: 0.75rem;
        border-radius: 0.5rem;
        background: var(--mat-sys-surface-container-high);
        font-family: 'Roboto Mono', ui-monospace, monospace;
        font-size: 0.78rem;
        line-height: 1.45;
        max-height: 16rem;
        overflow: auto;
        white-space: pre-wrap;
        overflow-wrap: anywhere;
      }
    }
  `,
})
export class AuditDetailDialog implements OnInit {
  protected readonly data = inject<AuditDetailDialogData>(MAT_DIALOG_DATA);
  private readonly api = inject(AdminApiService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly detail = signal<AuditLogDetail | null>(null);
  protected readonly formatDateTime = formatDateTime;

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api
      .getAuditLog(this.data.auditLogId)
      .pipe(
        finalize(() => this.loading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (detail) => this.detail.set(detail),
        error: (error: unknown) => this.error.set(normalizeProblem(error).message),
      });
  }

  protected pretty(state: Record<string, unknown> | null): string {
    if (!state || Object.keys(state).length === 0) {
      return '—';
    }
    return JSON.stringify(state, null, 2);
  }
}
