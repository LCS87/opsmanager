import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { finalize } from 'rxjs';
import { AdminApiService } from '../../../core/api/admin-api.service';
import { AuthService } from '../../../core/auth/auth.service';
import { PRIORITY_LABELS, PRIORITY_ORDER } from '../../../core/auth/permissions';
import { normalizeProblem } from '../../../core/http/problem-detail';
import { Priority, SlaPolicy } from '../../../core/models/api.models';
import { NotificationService } from '../../../core/notifications/notification.service';
import { formatDateTime } from '../../../shared/utils/date';
import { formatDuration } from '../../../shared/utils/duration';
import { SlaEditDialog, SlaEditDialogData } from './sla-edit-dialog';

/** Políticas de SLA por prioridade (ORG-01 / FE-03): leitura para todos, edição ADMIN/MANAGER. */
@Component({
  selector: 'app-sla-policies',
  imports: [
    MatCardModule,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule,
    MatDialogModule,
  ],
  templateUrl: './sla-policies.html',
  styleUrl: './sla-policies.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SlaPolicies {
  private readonly api = inject(AdminApiService);
  private readonly dialog = inject(MatDialog);
  private readonly notifications = inject(NotificationService);
  private readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly canManage = computed(() => this.auth.capabilities().manageSla);
  protected readonly loading = signal(true);
  protected readonly loadError = signal<string | null>(null);
  protected readonly policies = signal<SlaPolicy[]>([]);

  protected readonly priorityLabels = PRIORITY_LABELS;
  protected readonly formatDateTime = formatDateTime;
  protected readonly formatDuration = formatDuration;

  protected readonly orderedPolicies = computed(() => {
    const order = (priority: Priority): number => PRIORITY_ORDER.indexOf(priority);
    return [...this.policies()].sort((a, b) => order(a.priority) - order(b.priority));
  });

  constructor() {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.loadError.set(null);
    this.api
      .listSlaPolicies()
      .pipe(
        finalize(() => this.loading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (policies) => this.policies.set(policies),
        error: (error: unknown) => this.loadError.set(normalizeProblem(error).message),
      });
  }

  protected openEdit(policy: SlaPolicy): void {
    if (!this.canManage()) {
      return;
    }
    const data: SlaEditDialogData = { policy };
    this.dialog
      .open<SlaEditDialog, SlaEditDialogData, SlaPolicy | null>(SlaEditDialog, {
        data,
        width: '30rem',
        autoFocus: 'first-tabbable',
      })
      .afterClosed()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((updated) => {
        if (updated) {
          this.notifications.success('Política de SLA atualizada com sucesso.');
          this.load();
        }
      });
  }
}
