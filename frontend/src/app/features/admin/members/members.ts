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
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { finalize } from 'rxjs';
import { AdminApiService } from '../../../core/api/admin-api.service';
import { AuthService } from '../../../core/auth/auth.service';
import { ALL_ROLES, MEMBERSHIP_STATUS_LABELS, ROLE_LABELS } from '../../../core/auth/permissions';
import {
  Department,
  Member,
  MembershipStatus,
  PageResponse,
  Role,
} from '../../../core/models/api.models';
import { NotificationService } from '../../../core/notifications/notification.service';
import { MemberEditDialog, MemberEditDialogData } from './member-edit-dialog';

const EMPTY_PAGE: PageResponse<Member> = {
  content: [],
  page: 0,
  size: 20,
  totalElements: 0,
  totalPages: 0,
};

/** Gestão de membros (ORG-04 / FE-03): listagem com filtros e edição por diálogo. */
@Component({
  selector: 'app-members',
  imports: [
    ReactiveFormsModule,
    MatCardModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatButtonModule,
    MatIconModule,
    MatTableModule,
    MatPaginatorModule,
    MatProgressSpinnerModule,
    MatDialogModule,
  ],
  templateUrl: './members.html',
  styleUrl: './members.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Members {
  private readonly api = inject(AdminApiService);
  private readonly dialog = inject(MatDialog);
  private readonly notifications = inject(NotificationService);
  private readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly capabilities = this.auth.capabilities;
  protected readonly canManage = computed(() => this.capabilities().manageMembers);
  protected readonly roles = ALL_ROLES;
  protected readonly roleLabels = ROLE_LABELS;
  protected readonly statusLabels = MEMBERSHIP_STATUS_LABELS;
  protected readonly displayedColumns = ['member', 'role', 'department', 'status', 'actions'];

  protected readonly loading = signal(true);
  protected readonly page = signal<PageResponse<Member>>(EMPTY_PAGE);
  protected readonly pageIndex = signal(0);
  protected readonly pageSize = signal(20);
  protected readonly departments = signal<Department[]>([]);

  protected readonly filterForm = new FormGroup({
    q: new FormControl('', { nonNullable: true }),
    role: new FormControl<Role | ''>('', { nonNullable: true }),
    status: new FormControl<MembershipStatus | ''>('', { nonNullable: true }),
    departmentId: new FormControl('', { nonNullable: true }),
  });

  constructor() {
    this.loadDepartments();
    this.load();
  }

  protected applyFilters(): void {
    this.pageIndex.set(0);
    this.load();
  }

  protected clearFilters(): void {
    this.filterForm.reset({ q: '', role: '', status: '', departmentId: '' });
    this.pageIndex.set(0);
    this.load();
  }

  protected onPage(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
    this.load();
  }

  protected roleLabel(role: Role): string {
    return ROLE_LABELS[role];
  }

  protected statusLabel(status: MembershipStatus): string {
    return MEMBERSHIP_STATUS_LABELS[status];
  }

  protected openEdit(member: Member): void {
    if (!this.canManage()) {
      return;
    }
    const data: MemberEditDialogData = {
      member,
      departments: this.departments(),
      currentUserId: this.auth.user()?.id ?? null,
    };
    this.dialog
      .open<MemberEditDialog, MemberEditDialogData, Member | null>(MemberEditDialog, {
        data,
        width: '32rem',
        autoFocus: 'first-tabbable',
      })
      .afterClosed()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((updated) => {
        if (updated) {
          this.notifications.success('Membro atualizado com sucesso.');
          this.load();
        }
      });
  }

  private loadDepartments(): void {
    this.api
      .listDepartments()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (departments) => this.departments.set(departments),
        error: () => {
          // O errorInterceptor exibe o toast; o filtro de departamentos apenas fica vazio.
        },
      });
  }

  private load(): void {
    this.loading.set(true);
    const filters = this.filterForm.getRawValue();
    this.api
      .listMembers({
        q: filters.q.trim() || null,
        role: filters.role || null,
        status: filters.status || null,
        departmentId: filters.departmentId || null,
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
          // Mantém a página anterior; o toast de erro é exibido pelo errorInterceptor.
        },
      });
  }
}
