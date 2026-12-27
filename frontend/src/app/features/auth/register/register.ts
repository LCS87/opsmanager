import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import {
  EMAIL_VALIDATORS,
  optionalDocumentValidator,
  passwordRequirements,
  passwordsMatchValidator,
  strongPasswordValidator,
} from '../../../core/auth/validators';
import {
  applyServerFieldErrors,
  formErrorBanner,
  passwordMismatchErrorStateMatcher,
  toFormErrorState,
} from '../../../core/forms/form-errors';
import { NotificationService } from '../../../core/notifications/notification.service';

/** Cadastro de organização e primeiro administrador (AUTH-01). */
@Component({
  selector: 'app-register',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatCardModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './register.html',
  styleUrl: './register.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Register {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly form = new FormGroup(
    {
      organizationName: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, Validators.maxLength(120)],
      }),
      document: new FormControl('', {
        nonNullable: true,
        validators: [Validators.maxLength(20), optionalDocumentValidator],
      }),
      adminName: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, Validators.maxLength(120)],
      }),
      adminEmail: new FormControl('', { nonNullable: true, validators: EMAIL_VALIDATORS }),
      password: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, strongPasswordValidator],
      }),
      confirmPassword: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required],
      }),
    },
    { validators: passwordsMatchValidator },
  );

  protected readonly mismatchMatcher = passwordMismatchErrorStateMatcher;
  protected readonly submitting = signal(false);
  protected readonly hidePassword = signal(true);
  protected readonly formError = signal<string | null>(null);
  protected readonly serverErrors = signal<Record<string, string>>({});

  private readonly passwordValue = toSignal(this.form.controls.password.valueChanges, {
    initialValue: '',
  });
  protected readonly requirements = computed(() => passwordRequirements(this.passwordValue()));

  protected togglePassword(): void {
    this.hidePassword.update((hidden) => !hidden);
  }

  protected serverError(field: string): string | null {
    return this.serverErrors()[field] ?? null;
  }

  protected submit(): void {
    if (this.submitting()) {
      return;
    }
    this.form.markAllAsTouched();
    this.serverErrors.set({});
    applyServerFieldErrors(this.form, {});
    this.formError.set(null);
    if (this.form.invalid) {
      return;
    }
    this.submitting.set(true);
    const value = this.form.getRawValue();
    this.auth
      .register({
        organizationName: value.organizationName,
        document: value.document,
        adminName: value.adminName,
        adminEmail: value.adminEmail,
        password: value.password,
      })
      .pipe(
        finalize(() => this.submitting.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: () => {
          this.notifications.success('Organização criada com sucesso. Bem-vindo(a)!');
          void this.router.navigateByUrl('/app');
        },
        error: (error: unknown) => {
          const state = toFormErrorState(error, this.form);
          applyServerFieldErrors(this.form, state.fieldErrors);
          this.serverErrors.set(state.fieldErrors);
          this.formError.set(
            formErrorBanner(
              state,
              'Não foi possível criar a conta. Revise as informações e tente novamente.',
            ),
          );
        },
      });
  }
}
