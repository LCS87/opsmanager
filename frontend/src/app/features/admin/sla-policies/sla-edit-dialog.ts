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
import { ErrorStateMatcher } from '@angular/material/core';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { finalize } from 'rxjs';
import { AdminApiService } from '../../../core/api/admin-api.service';
import { PRIORITY_LABELS } from '../../../core/auth/permissions';
import {
  applyServerFieldErrors,
  formErrorBanner,
  toFormErrorState,
} from '../../../core/forms/form-errors';
import { SlaPolicy } from '../../../core/models/api.models';
import { formatDuration } from '../../../shared/utils/duration';

export interface SlaEditDialogData {
  policy: SlaPolicy;
}

function resolutionAtLeastResponse(group: AbstractControl): ValidationErrors | null {
  const response = Number(group.get('responseMinutes')?.value);
  const resolution = Number(group.get('resolutionMinutes')?.value);
  if (
    Number.isFinite(response) &&
    Number.isFinite(resolution) &&
    response > 0 &&
    resolution > 0 &&
    resolution < response
  ) {
    return { resolutionTooShort: true };
  }
  return null;
}

/** Diálogo de edição de prazos de SLA de uma prioridade (ORG-01 / FE-03). */
@Component({
  selector: 'app-sla-edit-dialog',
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
    <h2 mat-dialog-title>Política de SLA — {{ priorityLabel }}</h2>
    <mat-dialog-content>
      @if (formError(); as message) {
        <div class="banner banner--error" role="alert" data-testid="sla-dialog-error">
          <mat-icon aria-hidden="true">error</mat-icon>
          <span>{{ message }}</span>
        </div>
      }

      <form [formGroup]="form" (ngSubmit)="submit()" id="sla-form" class="dialog-form" novalidate>
        <mat-form-field appearance="outline">
          <mat-label>Prazo de resposta (minutos)</mat-label>
          <input
            matInput
            type="number"
            inputmode="numeric"
            min="1"
            step="1"
            formControlName="responseMinutes"
            required
            data-testid="sla-response-input"
          />
          <mat-hint>Equivale a {{ responsePreview() }}.</mat-hint>
          @if (
            form.controls.responseMinutes.touched &&
            (form.controls.responseMinutes.hasError('required') ||
              form.controls.responseMinutes.hasError('min') ||
              form.controls.responseMinutes.hasError('max'))
          ) {
            <mat-error>Informe um valor inteiro maior que zero.</mat-error>
          } @else if (fieldError('responseMinutes'); as message) {
            <mat-error>{{ message }}</mat-error>
          }
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Prazo de resolução (minutos)</mat-label>
          <input
            matInput
            type="number"
            inputmode="numeric"
            min="1"
            step="1"
            formControlName="resolutionMinutes"
            [errorStateMatcher]="resolutionErrorStateMatcher"
            required
            data-testid="sla-resolution-input"
          />
          <mat-hint>Equivale a {{ resolutionPreview() }}.</mat-hint>
          @if (
            form.controls.resolutionMinutes.touched &&
            (form.controls.resolutionMinutes.hasError('required') ||
              form.controls.resolutionMinutes.hasError('min') ||
              form.controls.resolutionMinutes.hasError('max'))
          ) {
            <mat-error>Informe um valor inteiro maior que zero.</mat-error>
          } @else if (
            form.controls.resolutionMinutes.touched && form.hasError('resolutionTooShort')
          ) {
            <mat-error>O prazo de resolução deve ser maior ou igual ao de resposta.</mat-error>
          } @else if (fieldError('resolutionMinutes'); as message) {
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
        form="sla-form"
        [disabled]="saving()"
        data-testid="save-sla-button"
      >
        @if (saving()) {
          <mat-spinner diameter="18" aria-hidden="true" />
          <span>Salvando...</span>
        } @else {
          <span>Salvar política</span>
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
export class SlaEditDialog {
  protected readonly data = inject<SlaEditDialogData>(MAT_DIALOG_DATA);
  protected readonly dialogRef =
    inject<MatDialogRef<SlaEditDialog, SlaPolicy | null>>(MatDialogRef);
  private readonly api = inject(AdminApiService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly priorityLabel = PRIORITY_LABELS[this.data.policy.priority];
  /** Exibe o erro de grupo `resolutionTooShort` no campo de resolução. */
  protected readonly resolutionErrorStateMatcher: ErrorStateMatcher = {
    isErrorState: (control, form) => {
      if (!control) {
        return false;
      }
      const tooShort = !!control.parent?.hasError('resolutionTooShort');
      const showable = control.touched || control.dirty || !!form?.submitted;
      return (control.invalid || tooShort) && showable;
    },
  };
  protected readonly saving = signal(false);
  protected readonly formError = signal<string | null>(null);
  protected readonly fieldErrors = signal<Record<string, string>>({});
  protected readonly responsePreview = signal(formatDuration(this.data.policy.responseMinutes));
  protected readonly resolutionPreview = signal(formatDuration(this.data.policy.resolutionMinutes));

  protected readonly form = new FormGroup(
    {
      responseMinutes: new FormControl(this.data.policy.responseMinutes, {
        nonNullable: true,
        validators: [Validators.required, Validators.min(1), Validators.max(525600)],
      }),
      resolutionMinutes: new FormControl(this.data.policy.resolutionMinutes, {
        nonNullable: true,
        validators: [Validators.required, Validators.min(1), Validators.max(525600)],
      }),
    },
    { validators: resolutionAtLeastResponse },
  );

  constructor() {
    this.form.valueChanges.pipe(takeUntilDestroyed()).subscribe((value) => {
      this.responsePreview.set(formatDuration(Number(value.responseMinutes)));
      this.resolutionPreview.set(formatDuration(Number(value.resolutionMinutes)));
    });
  }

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
    const value = this.form.getRawValue();
    this.saving.set(true);
    this.api
      .updateSlaPolicy(this.data.policy.priority, {
        responseMinutes: Number(value.responseMinutes),
        resolutionMinutes: Number(value.resolutionMinutes),
      })
      .pipe(
        finalize(() => this.saving.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (updated) => this.dialogRef.close(updated),
        error: (error: unknown) => {
          const state = toFormErrorState(error, this.form);
          applyServerFieldErrors(this.form, state.fieldErrors);
          this.fieldErrors.set(state.fieldErrors);
          this.formError.set(
            formErrorBanner(state, 'Não foi possível salvar a política de SLA. Tente novamente.'),
          );
        },
      });
  }
}
