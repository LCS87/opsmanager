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
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import {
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
import { normalizeProblem } from '../../../core/http/problem-detail';
import { NotificationService } from '../../../core/notifications/notification.service';

/**
 * Aceite público de convite (ORG-03): o convidado define nome e senha e é levado ao login. Erros
 * terminais (convite inválido, expirado, revogado ou já aceito) substituem o formulário por um
 * estado informativo.
 */
@Component({
  selector: 'app-accept-invitation',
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
  templateUrl: './accept-invitation.html',
  styleUrl: './accept-invitation.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AcceptInvitation {
  private readonly auth = inject(AuthService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  private readonly token = this.route.snapshot.paramMap.get('token') ?? '';

  protected readonly form = new FormGroup(
    {
      name: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, Validators.maxLength(120)],
      }),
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
  protected readonly terminalError = signal<string | null>(null);
  protected readonly serverErrors = signal<Record<string, string>>({});

  private readonly passwordValue = toSignal(this.form.controls.password.valueChanges, {
    initialValue: '',
  });
  protected readonly requirements = computed(() => passwordRequirements(this.passwordValue()));

  constructor() {
    if (!this.token) {
      this.terminalError.set(
        'Link de convite inválido. Solicite um novo convite ao administrador.',
      );
    }
  }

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
      .acceptInvitation(this.token, { name: value.name, password: value.password })
      .pipe(
        finalize(() => this.submitting.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (accepted) => {
          this.notifications.success(
            `Convite aceito! Bem-vindo(a) à ${accepted.organizationName}.`,
          );
          void this.router.navigate(['/login'], {
            queryParams: { email: accepted.email, invitationAccepted: 1 },
          });
        },
        error: (error: unknown) => {
          const problem = normalizeProblem(error);
          const isTerminal =
            problem.status === 404 ||
            (problem.errors.length === 0 && /convite/i.test(problem.message));
          if (isTerminal) {
            this.terminalError.set(problem.message);
            return;
          }
          const state = toFormErrorState(error, this.form);
          applyServerFieldErrors(this.form, state.fieldErrors);
          this.serverErrors.set(state.fieldErrors);
          this.formError.set(
            formErrorBanner(state, 'Não foi possível aceitar o convite. Tente novamente.'),
          );
        },
      });
  }
}
