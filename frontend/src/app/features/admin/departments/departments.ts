import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { finalize } from 'rxjs';
import { AdminApiService } from '../../../core/api/admin-api.service';
import { AuthService } from '../../../core/auth/auth.service';
import { Department } from '../../../core/models/api.models';
import { NotificationService } from '../../../core/notifications/notification.service';
import { ConfirmDialog, ConfirmDialogData } from '../../../shared/ui/confirm-dialog';
import { formatDate } from '../../../shared/utils/date';
import { DepartmentFormDialog, DepartmentFormDialogData } from './department-form-dialog';

/** Departamentos (ORG-02 / FE-03): listagem para todos, criação/renomeação/desativação por papel. */
@Component({
  selector: 'app-departments',
  imports: [
    ReactiveFormsModule,
    MatCardModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatButtonModule,
    MatIconModule,
    MatTableModule,
    MatProgressSpinnerModule,
    MatDialogModule,
  ],
  templateUrl: './departments.html',
  styleUrl: './departments.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Departments {
  private readonly api = inject(AdminApiService);
  private readonly dialog = inject(MatDialog);
  private readonly notifications = inject(NotificationService);
  private readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly capabilities = this.auth.capabilities;
  protected readonly canCreate = computed(() => this.capabilities().createDepartment);
  protected readonly canManage = computed(() => this.capabilities().manageDepartments);
  protected readonly displayedColumns = computed<string[]>(() =>
    this.canManage() ? ['name', 'status', 'createdAt', 'actions'] : ['name', 'status', 'createdAt'],
  );

  protected readonly loading = signal(true);
  protected readonly departments = signal<Department[]>([]);
  protected readonly formatDate = formatDate;

  protected readonly filterForm = new FormGroup({
    q: new FormControl('', { nonNullable: true }),
    active: new FormControl<'' | 'true' | 'false'>('', { nonNullable: true }),
  });

  constructor() {
    this.load();
  }

  protected applyFilters(): void {
    this.load();
  }

  protected clearFilters(): void {
    this.filterForm.reset({ q: '', active: '' });
    this.load();
  }

  protected openCreate(): void {
    if (!this.canCreate()) {
      return;
    }
    const data: DepartmentFormDialogData = { mode: 'create' };
    this.dialog
      .open<DepartmentFormDialog, DepartmentFormDialogData, Department | null>(
        DepartmentFormDialog,
        { data, width: '30rem', autoFocus: 'first-tabbable' },
      )
      .afterClosed()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((created) => {
        if (created) {
          this.notifications.success('Departamento criado com sucesso.');
          this.load();
        }
      });
  }

  protected openRename(department: Department): void {
    if (!this.canManage()) {
      return;
    }
    const data: DepartmentFormDialogData = { mode: 'rename', department };
    this.dialog
      .open<DepartmentFormDialog, DepartmentFormDialogData, Department | null>(
        DepartmentFormDialog,
        { data, width: '30rem', autoFocus: 'first-tabbable' },
      )
      .afterClosed()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((updated) => {
        if (updated) {
          this.notifications.success('Departamento atualizado com sucesso.');
          this.load();
        }
      });
  }

  protected deactivate(department: Department): void {
    if (!this.canManage()) {
      return;
    }
    const data: ConfirmDialogData = {
      title: 'Excluir departamento',
      message: `O departamento "${department.name}" será desativado. Só é possível excluir departamentos sem membros ativos vinculados. Deseja continuar?`,
      confirmLabel: 'Excluir',
      destructive: true,
    };
    this.dialog
      .open<ConfirmDialog, ConfirmDialogData, boolean>(ConfirmDialog, {
        data,
        width: '30rem',
      })
      .afterClosed()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((confirmed) => {
        if (!confirmed) {
          return;
        }
        this.api
          .deleteDepartment(department.id)
          .pipe(takeUntilDestroyed(this.destroyRef))
          .subscribe({
            next: () => {
              this.notifications.success('Departamento excluído com sucesso.');
              this.load();
            },
            error: () => {
              // O errorInterceptor exibe o detalhe (ex.: membros ativos vinculados) e recarrega.
              this.load();
            },
          });
      });
  }

  protected reactivate(department: Department): void {
    if (!this.canManage()) {
      return;
    }
    this.api
      .updateDepartment(department.id, { active: true })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.notifications.success('Departamento reativado com sucesso.');
          this.load();
        },
        error: () => {
          // Toast exibido pelo errorInterceptor.
        },
      });
  }

  private load(): void {
    this.loading.set(true);
    const filters = this.filterForm.getRawValue();
    const active = filters.active === '' ? null : filters.active === 'true';
    this.api
      .listDepartments({ q: filters.q.trim() || null, active })
      .pipe(
        finalize(() => this.loading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (departments) => this.departments.set(departments),
        error: () => {
          // Toast exibido pelo errorInterceptor.
        },
      });
  }
}
