import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTableModule } from '@angular/material/table';
import { finalize } from 'rxjs';
import { AdminApiService } from '../../../core/api/admin-api.service';
import { AuditLogSummary, PageResponse } from '../../../core/models/api.models';
import { formatDateTime } from '../../../shared/utils/date';
import { AuditDetailDialog, AuditDetailDialogData } from './audit-detail-dialog';

const EMPTY_PAGE: PageResponse<AuditLogSummary> = {
  content: [],
  page: 0,
  size: 20,
  totalElements: 0,
  totalPages: 0,
};

function toIso(value: string): string | null {
  if (!value) {
    return null;
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? null : date.toISOString();
}

/** Trilha de auditoria (AUD-01 / FE-03): consulta paginada com filtros e detalhe before/after. */
@Component({
  selector: 'app-audit-logs',
  imports: [
    ReactiveFormsModule,
    MatCardModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatIconModule,
    MatTableModule,
    MatPaginatorModule,
    MatProgressSpinnerModule,
    MatDialogModule,
  ],
  templateUrl: './audit.html',
  styleUrl: './audit.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AuditLogs {
  private readonly api = inject(AdminApiService);
  private readonly dialog = inject(MatDialog);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly formatDateTime = formatDateTime;
  protected readonly displayedColumns = [
    'occurredAt',
    'actor',
    'action',
    'entity',
    'summary',
    'actions',
  ];

  protected readonly loading = signal(true);
  protected readonly page = signal<PageResponse<AuditLogSummary>>(EMPTY_PAGE);
  protected readonly pageIndex = signal(0);
  protected readonly pageSize = signal(20);
  protected readonly filterError = signal<string | null>(null);

  protected readonly filterForm = new FormGroup({
    action: new FormControl('', { nonNullable: true }),
    entityType: new FormControl('', { nonNullable: true }),
    entityId: new FormControl('', { nonNullable: true }),
    from: new FormControl('', { nonNullable: true }),
    to: new FormControl('', { nonNullable: true }),
  });

  constructor() {
    this.load();
  }

  protected applyFilters(): void {
    const value = this.filterForm.getRawValue();
    if (value.from && value.to && new Date(value.from).getTime() > new Date(value.to).getTime()) {
      this.filterError.set('A data inicial deve ser anterior ou igual à data final.');
      return;
    }
    this.filterError.set(null);
    this.pageIndex.set(0);
    this.load();
  }

  protected clearFilters(): void {
    this.filterForm.reset({ action: '', entityType: '', entityId: '', from: '', to: '' });
    this.filterError.set(null);
    this.pageIndex.set(0);
    this.load();
  }

  protected onPage(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
    this.load();
  }

  protected openDetail(log: AuditLogSummary): void {
    const data: AuditDetailDialogData = { auditLogId: log.id };
    this.dialog.open<AuditDetailDialog, AuditDetailDialogData, void>(AuditDetailDialog, {
      data,
      width: '46rem',
      maxWidth: '94vw',
    });
  }

  private load(): void {
    this.loading.set(true);
    const filters = this.filterForm.getRawValue();
    this.api
      .listAuditLogs({
        action: filters.action.trim() || null,
        entityType: filters.entityType.trim() || null,
        entityId: filters.entityId.trim() || null,
        from: toIso(filters.from),
        to: toIso(filters.to),
        page: this.pageIndex(),
        size: this.pageSize(),
      })
      .pipe(
        finalize(() => this.loading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (page) => this.page.set(page),
        error: () => {
          // O errorInterceptor exibe o toast; a página anterior é mantida.
        },
      });
  }
}
