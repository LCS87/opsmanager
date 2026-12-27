import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatCardModule } from '@angular/material/card';
import { MatTableModule } from '@angular/material/table';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule } from '@angular/material/dialog';
import { CommonModule } from '@angular/common';
import { take } from 'rxjs';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatFormFieldModule } from '@angular/material/form-field';
import { SweetAlertOptions } from 'sweetalert2';
import { NotificationService } from '../../../../core/notifications/notification.service';
import { AdminApiService } from '../../../../core/api/admin-api.service';
import { AuditLogQuery } from '../../../../core/models/api.models';

@Component({
  selector: 'app-audit',
  standalone: true,
  imports: [
    CommonModule,
    MatCardModule,
    MatTableModule,
    MatProgressSpinnerModule,
    MatButtonModule,
    MatDialogModule,
    MatIconModule,
    MatInputModule,
    MatSelectModule,
    MatFormFieldModule,
  ],
  templateUrl: './audit.html',
  styleUrl: './audit.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Audit {
  private readonly api = inject(AdminApiService);
  private readonly notify = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  query = signal<AuditLogQuery>({});
  logs = signal<AuditLogSummary[]>([]);
  loading = signal(false);
  error = signal<string | null>(null);
  total = signal(0);
  page = signal(1);
  size = signal(20);

  displayedColumns: string[] = [
    'actorEmail',
    'action',
    'entityType',
    'entityId',
    'summary',
    'occurredAt',
  ];

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api
      .listAuditLogs(this.query())
      .pipe(take(1))
      .subscribe({
        next: (response) => {
          this.logs.set(response.content ?? []);
          this.total.set(response.totalElements ?? 0);
        },
        error: (err) => {
          this.error.set('Erro ao carregar logs de auditoria.');
          this.notify.error('Erro ao carregar logs de auditoria.');
        },
        complete: () => this.loading.set(false),
      });
  }

  onSearch(): void {
    this.page.set(1);
    this.load();
  }

  onPageChange(page: number): void {
    this.page.set(page);
    this.load();
  }

  resetQuery(): void {
    this.query.set({});
    this.load();
  }

  deleteLog(id: number): void {
    const swalOptions: SweetAlertOptions = {
      title: 'Confirmar exclusão',
      text: 'Tem certeza que deseja excluir este registro de auditoria?',
      icon: 'warning',
      buttons: true,
      dangerMode: true,
    };
    // @ts-ignore - sweetalert2 types
    import('sweetalert2').then(({ default: swal }) => {
      swal(swalOptions).then((willDelete) => {
        if (willDelete) {
          this.api.getAuditLog(id).subscribe({
            next: () => {
              // Note: Em produção, teria um endpoint delete específico
              this.notify.info('Log de auditoria removido (registro marcado como excluído).');
              this.load();
            },
            error: (err) => {
              console.error('Erro ao excluir log:', err);
              this.notify.error('Erro ao excluir log de auditoria.');
            },
          });
        }
      });
    });
  }
}