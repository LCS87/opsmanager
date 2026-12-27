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
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { finalize } from 'rxjs';
import { AdminApiService } from '../../../core/api/admin-api.service';
import { INVITABLE_ROLES, ROLE_LABELS } from '../../../core/auth/permissions';
import { EMAIL_VALIDATORS } from '../../../core/auth/validators';
import {
  applyServerFieldErrors,
  formErrorBanner,
  toFormErrorState,
} from '../../../core/forms/form-errors';
import { Department, InvitationCreated } from '../../../core/models/api.models';
import { NotificationService } from '../../../core/notifications/notification.service';
import { formatDateTime } from '../../../shared/utils/date';

export interface InvitationCreateDialogData {
  departments: Department[];
}

type InvitableRole = (typeof INVITABLE_ROLES)[number];

/** Diálogo de criação de convite (ORG-03 / FE-03): exibe o link com token uma única vez. */
@Component({
  selector: 'app-invitation-create-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (created(); as invitation) {
      <h2 mat-dialog-title>Convite criado</h2>
      <mat-dialog-content>
        <div class="banner banner--success" role="status" data-testid="invitation-created-banner">
          <mat-icon aria-hidden="true">mark_email_read</mat-icon>
          <span
            >Convite para <strong>{{ invitation.email }}</strong> criado com sucesso.</span
          >
        </div>

        <p class="created-hint">
          Compartilhe o link abaixo com a pessoa convidada. Por segurança, ele é exibido apenas
          agora e expira em <strong>{{ formatDateTime(invitation.expiresAt) }}</strong>.
        </p>

        <mat-form-field appearance="outline" class="link-field">
          <mat-label>Link do convite</mat-label>
          <input
            matInput
            readonly
            [value]="link()"
            (focus)="selectAll($event)"
            data-testid="invitation-link-input"
          />
          <button
            matIconButton
            matSuffix
            type="button"
            aria-label="Copiar link do convite"
            (click)="copyLink()"
            data-testid="copy-invitation-link"
          >
            <mat-icon aria-hidden="true">content_copy</mat-icon>
          </button>
        </mat-form-field>

        @if (copied()) {
          <p class="copied-hint" role="status">Link copiado para a área de transferência.</p>
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button
          matButton="filled"
          type="button"
          (click)="dialogRef.close(created())"
          data-testid="finish-invitation-button"
        >
          Concluir
        </button>
      </mat-dialog-actions>
    } @else {
      <h2 mat-dialog-title>Novo convite</h2>
      <mat-dialog-content>
        @if (formError(); as message) {
          <div class="banner banner--error" role="alert" data-testid="invitation-dialog-error">
            <mat-icon aria-hidden="true">error</mat-icon>
            <span>{{ message }}</span>
          </div>
        }

        <form
          [formGroup]="form"
          (ngSubmit)="submit()"
          id="invitation-form"
          class="dialog-form"
          novalidate
        >
          <mat-form-field appearance="outline">
            <mat-label>E-mail</mat-label>
            <input
              matInput
              type="email"
              formControlName="email"
              autocomplete="off"
              placeholder="pessoa@empresa.com"
              required
              data-testid="invitation-email-input"
            />
            @if (form.controls.email.touched && form.controls.email.hasError('required')) {
              <mat-error>Informe o e-mail.</mat-error>
            } @else if (form.controls.email.touched && form.controls.email.hasError('email')) {
              <mat-error>Informe um e-mail válido.</mat-error>
            } @else if (fieldError('email'); as message) {
              <mat-error>{{ message }}</mat-error>
            }
          </mat-form-field>

          <mat-form-field appearance="outline">
            <mat-label>Papel</mat-label>
            <mat-select formControlName="role" data-testid="invitation-role-select">
              @for (role of roles; track role) {
                <mat-option [value]="role">{{ roleLabels[role] }}</mat-option>
              }
            </mat-select>
            <mat-hint>Convites não podem atribuir o papel de administrador.</mat-hint>
          </mat-form-field>

          <mat-form-field appearance="outline">
            <mat-label>Departamento (opcional)</mat-label>
            <mat-select formControlName="departmentId" data-testid="invitation-department-select">
              <mat-option value="">Sem departamento</mat-option>
              @for (department of data.departments; track department.id) {
                <mat-option [value]="department.id">{{ department.name }}</mat-option>
              }
            </mat-select>
          </mat-form-field>
        </form>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button matButton type="button" (click)="dialogRef.close()">Cancelar</button>
        <button
          matButton="filled"
          type="submit"
          form="invitation-form"
          [disabled]="saving()"
          data-testid="save-invitation-button"
        >
          @if (saving()) {
            <mat-spinner diameter="18" aria-hidden="true" />
            <span>Enviando...</span>
          } @else {
            <span>Criar convite</span>
          }
        </button>
      </mat-dialog-actions>
    }
  `,
  styles: `
    .banner {
      margin-bottom: 0.75rem;
    }

    .created-hint {
      margin: 0 0 0.75rem;
      font: var(--mat-sys-body-medium);
      color: var(--mat-sys-on-surface-variant);
    }

    .link-field {
      width: 100%;
    }

    .copied-hint {
      margin: 0;
      color: #1b5e20;
      font: var(--mat-sys-body-small);
    }
  `,
})
export class InvitationCreateDialog {
  protected readonly data = inject<InvitationCreateDialogData>(MAT_DIALOG_DATA);
  protected readonly dialogRef =
    inject<MatDialogRef<InvitationCreateDialog, InvitationCreated | null>>(MatDialogRef);
  private readonly api = inject(AdminApiService);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly roles = INVITABLE_ROLES;
  protected readonly roleLabels = ROLE_LABELS;
  protected readonly formatDateTime = formatDateTime;

  protected readonly form = new FormGroup({
    email: new FormControl('', { nonNullable: true, validators: EMAIL_VALIDATORS }),
    role: new FormControl<InvitableRole>('AGENT', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    departmentId: new FormControl('', { nonNullable: true }),
  });

  protected readonly saving = signal(false);
  protected readonly formError = signal<string | null>(null);
  protected readonly fieldErrors = signal<Record<string, string>>({});
  protected readonly created = signal<InvitationCreated | null>(null);
  protected readonly copied = signal(false);

  protected readonly link = computed(() => {
    const token = this.created()?.token;
    if (!token) {
      return '';
    }
    const origin = globalThis.location?.origin ?? '';
    return `${origin}/invitations/${encodeURIComponent(token)}/accept`;
  });

  protected fieldError(field: string): string | null {
    return this.fieldErrors()[field] ?? null;
  }

  protected selectAll(event: Event): void {
    const input = event.target as HTMLInputElement | null;
    input?.select();
  }

  protected async copyLink(): Promise<void> {
    const value = this.link();
    if (!value) {
      return;
    }
    try {
      await navigator.clipboard.writeText(value);
      this.copied.set(true);
      this.notifications.success('Link do convite copiado.');
    } catch {
      this.copied.set(false);
      this.notifications.info('Não foi possível copiar automaticamente. Selecione o link e copie.');
    }
  }

  protected submit(): void {
    if (this.saving()) {
      return;
    }
    this.form.markAllAsTouched();
    this.formError.set(null);
    this.fieldErrors.set({});
    applyServerFieldErrors(this.form, {});
    if (this.form.invalid) {
      return;
    }
    this.saving.set(true);
    const value = this.form.getRawValue();
    this.api
      .createInvitation({
        email: value.email,
        role: value.role,
        departmentId: value.departmentId || null,
      })
      .pipe(
        finalize(() => this.saving.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (created) => this.created.set(created),
        error: (error: unknown) => {
          const state = toFormErrorState(error, this.form);
          applyServerFieldErrors(this.form, state.fieldErrors);
          this.fieldErrors.set(state.fieldErrors);
          this.formError.set(
            formErrorBanner(state, 'Não foi possível criar o convite. Tente novamente.'),
          );
        },
      });
  }
}
