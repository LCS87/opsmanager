import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { finalize } from 'rxjs';
import { AdminApiService } from '../../../core/api/admin-api.service';
import { INVITATION_STATUS_LABELS, ROLE_LABELS } from '../../../core/auth/permissions';
import {
  Department,
  Invitation,
  InvitationCreated,
  InvitationStatus,
  Role,
} from '../../../core/models/api.models';
import { NotificationService } from '../../../core/notifications/notification.service';
import { ConfirmDialog, ConfirmDialogData } from '../../../shared/ui/confirm-dialog';
import { formatDateTime } from '../../../shared/utils/date';
import { InvitationCreateDialog, InvitationCreateDialogData } from './invitation-create-dialog';

/** Convites (ORG-03 / FE-03): criação com link de uso único, listagem por status e revogação. */
@Component({
  selector: 'app-invitations',
  imports: [
    ReactiveFormsModule,
    MatCardModule,
    MatFormFieldModule,
    MatSelectModule,
    MatButtonModule,
    MatIconModule,
    MatTableModule,
    MatProgressSpinnerModule,
    MatDialogModule,
  ],
  templateUrl: './invitations.html',
  styleUrl: './invitations.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Invitations {
  private readonly api = inject(AdminApiService);
  private readonly dialog = inject(MatDialog);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly roleLabels = ROLE_LABELS;
  protected readonly statusLabels = INVITATION_STATUS_LABELS;
  protected readonly formatDateTime = formatDateTime;
  protected readonly displayedColumns = [
    'email',
    'role',
    'department',
    'status',
    'expiresAt',
    'actions',
  ];

  protected readonly loading = signal(true);
  protected readonly invitations = signal<Invitation[]>([]);
  protected readonly activeDepartments = signal<Department[]>([]);

  protected readonly filterForm = new FormGroup({
    status: new FormControl<InvitationStatus | ''>('', { nonNullable: true }),
  });

  constructor() {
    this.load();
    this.loadDepartments();
  }

  protected applyFilters(): void {
    this.load();
  }

  protected clearFilters(): void {
    this.filterForm.reset({ status: '' });
    this.load();
  }

  protected roleLabel(role: Role): string {
    return ROLE_LABELS[role];
  }

  protected statusLabel(status: InvitationStatus): string {
    return INVITATION_STATUS_LABELS[status];
  }

  protected openCreate(): void {
    const data: InvitationCreateDialogData = { departments: this.activeDepartments() };
    this.dialog
      .open<InvitationCreateDialog, InvitationCreateDialogData, InvitationCreated | null>(
        InvitationCreateDialog,
        { data, width: '32rem', autoFocus: 'first-tabbable' },
      )
      .afterClosed()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((created) => {
        if (created) {
          this.notifications.success(`Convite criado para ${created.email}.`);
        }
        // Recarrega sempre: o convite pode ter sido criado mesmo se o diálogo for fechado no X.
        this.load();
      });
  }

  protected revoke(invitation: Invitation): void {
    const data: ConfirmDialogData = {
      title: 'Revogar convite',
      message: `O convite enviado para ${invitation.email} deixará de ser aceito. Deseja continuar?`,
      confirmLabel: 'Revogar',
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
          .revokeInvitation(invitation.id)
          .pipe(takeUntilDestroyed(this.destroyRef))
          .subscribe({
            next: () => {
              this.notifications.success('Convite revogado com sucesso.');
              this.load();
            },
            error: () => {
              // O errorInterceptor exibe o motivo (ex.: convite expirado) e recarregamos a lista.
              this.load();
            },
          });
      });
  }

  private loadDepartments(): void {
    this.api
      .listDepartments({ active: true })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (departments) => this.activeDepartments.set(departments),
        error: () => {
          // Toast exibido pelo errorInterceptor.
        },
      });
  }

  private load(): void {
    this.loading.set(true);
    const status = this.filterForm.controls.status.value || undefined;
    this.api
      .listInvitations(status)
      .pipe(
        finalize(() => this.loading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (invitations) => this.invitations.set(invitations),
        error: () => {
          // Toast exibido pelo errorInterceptor.
        },
      });
  }
}
