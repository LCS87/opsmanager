import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { finalize } from 'rxjs';
import { AdminApiService } from '../../../core/api/admin-api.service';
import { ALL_ROLES, MEMBERSHIP_STATUS_LABELS, ROLE_LABELS } from '../../../core/auth/permissions';
import { normalizeProblem } from '../../../core/http/problem-detail';
import {
  Department,
  Member,
  MembershipStatus,
  Role,
  UpdateMemberPayload,
} from '../../../core/models/api.models';

export interface MemberEditDialogData {
  member: Member;
  departments: Department[];
  currentUserId: string | null;
}

/** Diálogo de alteração de papel, departamento e status de um membro (ORG-04 / FE-03). */
@Component({
  selector: 'app-member-edit-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatFormFieldModule,
    MatSelectModule,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h2 mat-dialog-title>Editar membro</h2>
    <mat-dialog-content>
      <p class="member-identity">
        <strong>{{ data.member.name }}</strong>
        <span>{{ data.member.email }}</span>
      </p>

      @if (isSelf()) {
        <div class="banner banner--info" role="status">
          <mat-icon aria-hidden="true">info</mat-icon>
          <span>Você não pode alterar seu próprio papel ou status de membership.</span>
        </div>
      }

      @if (error(); as message) {
        <div class="banner banner--error" role="alert" data-testid="member-dialog-error">
          <mat-icon aria-hidden="true">error</mat-icon>
          <span>{{ message }}</span>
        </div>
      }

      <form
        [formGroup]="form"
        (ngSubmit)="submit()"
        id="member-edit-form"
        class="dialog-form"
        novalidate
      >
        <mat-form-field appearance="outline">
          <mat-label>Papel</mat-label>
          <mat-select formControlName="role" data-testid="member-role-select">
            @for (role of roles; track role) {
              <mat-option [value]="role">{{ roleLabels[role] }}</mat-option>
            }
          </mat-select>
          @if (isSelf()) {
            <mat-hint>Seu próprio papel não pode ser alterado.</mat-hint>
          }
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Departamento</mat-label>
          <mat-select
            formControlName="departmentId"
            [disabled]="departmentOptions.length === 0"
            data-testid="member-department-select"
          >
            @for (department of departmentOptions; track department.id) {
              <mat-option [value]="department.id">
                {{ department.name }}{{ department.active ? '' : ' (inativo)' }}
              </mat-option>
            }
          </mat-select>
          @if (departmentOptions.length === 0) {
            <mat-hint>Nenhum departamento ativo disponível.</mat-hint>
          }
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Status</mat-label>
          <mat-select formControlName="status" data-testid="member-status-select">
            <mat-option value="ACTIVE">{{ statusLabels.ACTIVE }}</mat-option>
            <mat-option value="DISABLED">{{ statusLabels.DISABLED }}</mat-option>
          </mat-select>
          <mat-hint>Mudanças de papel ou status revogam as sessões do membro.</mat-hint>
        </mat-form-field>
      </form>
    </mat-dialog-content>

    <mat-dialog-actions align="end">
      <button matButton type="button" (click)="dialogRef.close()">Cancelar</button>
      <button
        matButton="filled"
        type="submit"
        form="member-edit-form"
        [disabled]="saving()"
        data-testid="save-member-button"
      >
        @if (saving()) {
          <mat-spinner diameter="18" aria-hidden="true" />
          <span>Salvando...</span>
        } @else {
          <span>Salvar</span>
        }
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    .member-identity {
      display: flex;
      flex-direction: column;
      margin: 0 0 0.75rem;

      span {
        color: var(--mat-sys-on-surface-variant);
        font: var(--mat-sys-body-small);
      }
    }

    .banner {
      margin-bottom: 0.75rem;
    }
  `,
})
export class MemberEditDialog {
  protected readonly data = inject<MemberEditDialogData>(MAT_DIALOG_DATA);
  protected readonly dialogRef =
    inject<MatDialogRef<MemberEditDialog, Member | null>>(MatDialogRef);
  private readonly api = inject(AdminApiService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly roles = ALL_ROLES;
  protected readonly roleLabels = ROLE_LABELS;
  protected readonly statusLabels = MEMBERSHIP_STATUS_LABELS;
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly isSelf = signal(this.data.member.userId === this.data.currentUserId);

  protected readonly departmentOptions: Department[] = this.data.departments.filter(
    (department) => department.active || department.id === this.data.member.departmentId,
  );

  protected readonly form = new FormGroup({
    role: new FormControl<Role>(this.data.member.role, {
      nonNullable: true,
      validators: [Validators.required],
    }),
    departmentId: new FormControl<string>(this.data.member.departmentId ?? '', {
      nonNullable: true,
    }),
    status: new FormControl<MembershipStatus>(this.data.member.status, {
      nonNullable: true,
      validators: [Validators.required],
    }),
  });

  constructor() {
    if (this.isSelf()) {
      this.form.controls.role.disable({ emitEvent: false });
      this.form.controls.status.disable({ emitEvent: false });
    }
  }

  protected submit(): void {
    if (this.saving()) {
      return;
    }
    this.error.set(null);
    const value = this.form.getRawValue();
    const payload: UpdateMemberPayload = {};
    if (!this.isSelf() && value.role !== this.data.member.role) {
      payload.role = value.role;
    }
    if (!this.isSelf() && value.status !== this.data.member.status) {
      payload.status = value.status;
    }
    if (value.departmentId && value.departmentId !== (this.data.member.departmentId ?? '')) {
      payload.departmentId = value.departmentId;
    }
    if (Object.keys(payload).length === 0) {
      this.dialogRef.close(null);
      return;
    }
    this.saving.set(true);
    this.api
      .updateMember(this.data.member.id, payload)
      .pipe(
        finalize(() => this.saving.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (updated) => this.dialogRef.close(updated),
        error: (error: unknown) => this.error.set(normalizeProblem(error).message),
      });
  }
}
