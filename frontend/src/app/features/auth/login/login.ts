import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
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
import { safeReturnUrl } from '../../../core/auth/return-url';
import { EMAIL_VALIDATORS } from '../../../core/auth/validators';
import {
  applyServerFieldErrors,
  formErrorBanner,
  toFormErrorState,
} from '../../../core/forms/form-errors';
import { NotificationService } from '../../../core/notifications/notification.service';

/** Tela de login (AUTH-02): validação, mensagens de erro genéricas e retorno ao destino original. */
@Component({
  selector: 'app-login',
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
  templateUrl: './login.html',
  styleUrl: './login.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Login {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly form = new FormGroup({
    email: new FormControl('', { nonNullable: true, validators: EMAIL_VALIDATORS }),
    password: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(128)],
    }),
  });

  protected readonly submitting = signal(false);
  protected readonly hidePassword = signal(true);
  protected readonly formError = signal<string | null>(null);
  protected readonly serverErrors = signal<Record<string, string>>({});
  protected readonly infoMessage = signal<string | null>(null);

  private readonly returnUrl: string;

  constructor() {
    const params = this.route.snapshot.queryParamMap;
    this.returnUrl = safeReturnUrl(params.get('returnUrl'));
    const invitedEmail = params.get('email');
    if (invitedEmail) {
      this.form.controls.email.setValue(invitedEmail);
    }
    if (params.get('sessionExpired')) {
      this.infoMessage.set('Sua sessão expirou. Entre novamente para continuar.');
    } else if (params.get('passwordChanged')) {
      this.infoMessage.set('Senha alterada com sucesso. Entre novamente com sua nova senha.');
    } else if (params.get('invitationAccepted')) {
      this.infoMessage.set(
        'Convite aceito! Entre com seu e-mail e senha para acessar a organização.',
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
    const { email, password } = this.form.getRawValue();
    this.auth
      .login(email, password)
      .pipe(
        finalize(() => this.submitting.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (response) => {
          this.notifications.success(`Bem-vindo(a), ${response.user.name}!`);
          void this.router.navigateByUrl(this.returnUrl);
        },
        error: (error: unknown) => {
          const state = toFormErrorState(error, this.form);
          applyServerFieldErrors(this.form, state.fieldErrors);
          this.serverErrors.set(state.fieldErrors);
          this.formError.set(
            formErrorBanner(
              state,
              'Não foi possível entrar. Verifique os dados e tente novamente.',
            ),
          );
        },
      });
  }
}
