import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { finalize } from 'rxjs';
import { AdminApiService } from '../../../core/api/admin-api.service';
import {
  applyServerFieldErrors,
  formErrorBanner,
  toFormErrorState,
} from '../../../core/forms/form-errors';
import { Department } from '../../../core/models/api.models';

export interface DepartmentFormDialogData {
  mode: 'create' | 'rename';
  department?: Department;
}

/** Nome obrigatório e não pode conter apenas espaços em branco. */
function notBlank(control: AbstractControl): ValidationErrors | null {
  const value = (control.value as string | null)?.trim();
  return value ? null : { required: true };
}

/** Diálogo de criação/renomeação de departamento (ORG-02 / FE-03). */
@Component({
  selector: 'app-department-form-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h2 mat-dialog-title>
      {{ data.mode === 'create' ? 'Novo departamento' : 'Renomear departamento' }}
    </h2>
    <mat-dialog-content>
      @if (formError(); as message) {
        <div class="banner banner--error" role="alert" data-testid="department-dialog-error">
          <mat-icon aria-hidden="true">error</mat-icon>
          <span>{{ message }}</span>
        </div>
      }

      <form
        [formGroup]="form"
        (ngSubmit)="submit()"
        id="department-form"
        class="dialog-form"
        novalidate
      >
        <mat-form-field appearance="outline">
          <mat-label>Nome do departamento</mat-label>
          <input
            matInput
            formControlName="name"
            maxlength="120"
            placeholder="Ex.: Operações"
            required
            data-testid="department-name-input"
          />
          <mat-hint>O nome é único na organização (ignorando maiúsculas/minúsculas).</mat-hint>
          @if (form.controls.name.touched && form.controls.name.hasError('required')) {
            <mat-error>Informe o nome do departamento.</mat-error>
          } @else if (form.controls.name.touched && form.controls.name.hasError('maxlength')) {
            <mat-error>O nome deve ter no máximo 120 caracteres.</mat-error>
          } @else if (fieldError('name'); as message) {
            <mat-error>{{ message }}</mat-error>
          }
        </mat-form-field>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button matButton type="button" (click)="dialogRef.close()">Cancelar</button>
      <button
        matButton="filled"
        type="submit"
        form="department-form"
        [disabled]="saving()"
        data-testid="save-department-button"
      >
        @if (saving()) {
          <mat-spinner diameter="18" aria-hidden="true" />
          <span>Salvando...</span>
        } @else {
          <span>{{ data.mode === 'create' ? 'Criar' : 'Salvar' }}</span>
        }
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    .banner {
      margin-bottom: 0.75rem;
    }
  `,
})
export class DepartmentFormDialog {
  protected readonly data = inject<DepartmentFormDialogData>(MAT_DIALOG_DATA);
  protected readonly dialogRef =
    inject<MatDialogRef<DepartmentFormDialog, Department | null>>(MatDialogRef);
  private readonly api = inject(AdminApiService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly form = new FormGroup({
    name: new FormControl(this.data.department?.name ?? '', {
      nonNullable: true,
      validators: [notBlank, Validators.maxLength(120)],
    }),
  });
  protected readonly saving = signal(false);
  protected readonly formError = signal<string | null>(null);
  protected readonly fieldErrors = signal<Record<string, string>>({});

  protected fieldError(field: string): string | null {
    return this.fieldErrors()[field] ?? null;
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
    const name = this.form.controls.name.value.trim();
    this.saving.set(true);
    const request =
      this.data.mode === 'create' || !this.data.department
        ? this.api.createDepartment(name)
        : this.api.updateDepartment(this.data.department.id, { name });

    request
      .pipe(
        finalize(() => this.saving.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (department) => this.dialogRef.close(department),
        error: (error: unknown) => {
          const state = toFormErrorState(error, this.form);
          applyServerFieldErrors(this.form, state.fieldErrors);
          this.fieldErrors.set(state.fieldErrors);
          this.formError.set(
            formErrorBanner(state, 'Não foi possível salvar o departamento. Tente novamente.'),
          );
        },
      });
  }
}
