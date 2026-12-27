import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatTableModule } from '@angular/material/table';
import { MatPaginatorModule } from '@angular/material/paginator';
import { MatSortModule } from '@angular/material/sort';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { FormsModule } from '@angular/forms';
import { CommonModule } from '@angular/common';
import { MatDividerModule } from '@angular/material/divider';
import { take } from 'rxjs';
import { Asset } from '../../../../core/models/api.models';
import { NotificationService } from '../../../../core/notifications/notification.service';
import { ConfirmDialog, ConfirmDialogData } from '../../../shared/ui/confirm-dialog';
import { buildParams } from '../../../../core/http/problem-detail';
import { AdminApiService } from '../../../../core/api/admin-api.service';

@Component({
  selector: 'app-assets',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    MatTableModule,
    MatPaginatorModule,
    MatSortModule,
    MatButtonModule,
    MatCardModule,
    MatIconModule,
    MatMenuModule,
    MatProgressSpinnerModule,
    MatDividerModule,
  ],
  templateUrl: './assets.html',
  styleUrl: './assets.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Assets {
  private readonly api = inject(AdminApiService);
  private readonly notify = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  // Sinais reativos
  assets = signal<Asset[]>([]);
  loading = signal(false);
  error = signal<string | null>(null);

  // Tabela
  displayedColumns: string[] = [
    'code',
    'name',
    'type',
    'criticality',
    'status',
    'custodian',
    'actions',
  ];

  // Filtros
  statusFilter = signal<string>('');
  searchQuery = signal<string>('');

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api
      .listAssets(
        this.statusFilter(),
        this.searchQuery(),
      )
      .pipe(take(1))
      .subscribe({
        next: (page) => {
          this.assets.set(page.content);
        },
        error: (err) => {
          this.error.set('Erro ao carregar ativos. Tente novamente.');
          this.notify.error('Erro ao carregar ativos.');
        },
        complete: () => this.loading.set(false),
      });
  }

  clearFilters(): void {
    this.statusFilter.set('');
    this.searchQuery.set('');
    this.load();
  }

  remove(id: UUID): void {
    const dialogRef = ConfirmDialog.open({
      data: {
        title: 'Excluir ativo',
        message: 'Tem certeza que deseja excluir este ativo?',
        confirmLabel: 'Excluir',
        cancelLabel: 'Cancelar',
        destructive: true,
      },
    });

    dialogRef.afterClosed().subscribe((result) => {
      if (result) {
        // TODO: chamar API de exclusão (quando houver endpoint)
        this.notify.info('Funcionalidade de exclusão planejada para futura fase.');
      }
    });
  }
}