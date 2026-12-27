import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { finalize } from 'rxjs';
import { AdminApiService } from '../../../core/api/admin-api.service';
import { AuthService } from '../../../core/auth/auth.service';
import { optionalDocumentValidator } from '../../../core/auth/validators';
import { applyServerFieldErrors, toFormErrorState } from '../../../core/forms/form-errors';
import { normalizeProblem } from '../../../core/http/problem-detail';
import { Organization, UpdateOrganizationPayload } from '../../../core/models/api.models';
import { NotificationService } from '../../../core/notifications/notification.service';
import { formatDateTime } from '../../../shared/utils/date';
import { COMMON_TIMEZONES } from '../../../shared/utils/timezones';

/** Configurações da organização (ORG-01 / FE-03): leitura para todos, edição restrita a ORG_ADMIN. */
@Component({
  selector: 'app-settings',
  imports: [
    ReactiveFormsModule,
    MatCardModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './settings.html',
  styleUrl: './settings.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Settings {
  private readonly api = inject(AdminApiService);
  private readonly auth = inject(AuthService);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly canManage = computed(() => this.auth.capabilities().manageOrganization);
  protected readonly loading = signal(true);
  protected readonly loadError = signal<string | null>(null);
  protected readonly organization = signal<Organization | null>(null);
  protected readonly saving = signal(false);
  protected readonly formError = signal<string | null>(null);
  protected readonly fieldErrors = signal<Record<string, string>>({});
  protected readonly timezones = signal(COMMON_TIMEZONES);
  protected readonly formatDateTime = formatDateTime;

  protected readonly formattedUpdatedAt = computed(() =>
    formatDateTime(this.organization()?.updatedAt),
  );

  protected readonly form = new FormGroup({
    name: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(120)],
    }),
    document: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(20), optionalDocumentValidator],
    }),
    timezone: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(64)],
    }),
  });

  constructor() {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.loadError.set(null);
    this.api
      .getOrganization()
      .pipe(
        finalize(() => this.loading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (organization) => this.applyOrganization(organization),
        error: (error: unknown) => this.loadError.set(normalizeProblem(error).message),
      });
  }

  protected serverError(field: string): string | null {
    return this.fieldErrors()[field] ?? null;
  }

  protected save(): void {
    if (this.saving() || !this.canManage()) {
      return;
    }
    this.form.markAllAsTouched();
    this.formError.set(null);
    this.fieldErrors.set({});
    applyServerFieldErrors(this.form, {});
    if (this.form.invalid) {
      return;
    }
    const value = this.form.getRawValue();
    const payload: UpdateOrganizationPayload = {
      name: value.name.trim(),
      timezone: value.timezone,
    };
    const document = value.document.trim();
    if (document) {
      payload.document = document;
    }
    this.saving.set(true);
    this.api
      .updateOrganization(payload)
      .pipe(
        finalize(() => this.saving.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (updated) => {
          this.applyOrganization(updated);
          this.auth.renameOrganization(updated.id, updated.name);
          this.notifications.success('Configurações da organização atualizadas.');
        },
        error: (error: unknown) => {
          const state = toFormErrorState(error, this.form);
          applyServerFieldErrors(this.form, state.fieldErrors);
          this.fieldErrors.set(state.fieldErrors);
          this.formError.set(state.formError);
        },
      });
  }

  private applyOrganization(organization: Organization): void {
    this.organization.set(organization);
    // Garante que o fuso atual apareça na lista mesmo se não for um dos comuns.
    if (!COMMON_TIMEZONES.some((zone) => zone.value === organization.timezone)) {
      this.timezones.set([
        { value: organization.timezone, label: organization.timezone },
        ...COMMON_TIMEZONES,
      ]);
    }
    this.form.reset({
      name: organization.name,
      document: organization.document ?? '',
      timezone: organization.timezone,
    });
    if (this.canManage()) {
      this.form.enable({ emitEvent: false });
    } else {
      this.form.disable({ emitEvent: false });
    }
  }
}
