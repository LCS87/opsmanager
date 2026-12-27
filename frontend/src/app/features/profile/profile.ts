import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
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
import { Router } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import {
  passwordRequirements,
  passwordsMatchValidator,
  strongPasswordValidator,
} from '../../core/auth/validators';
import {
  applyServerFieldErrors,
  passwordMismatchErrorStateMatcher,
  toFormErrorState,
} from '../../core/forms/form-errors';
import { normalizeProblem } from '../../core/http/problem-detail';
import { UserProfile } from '../../core/models/api.models';
import { NotificationService } from '../../core/notifications/notification.service';
import { formatDateTime } from '../../shared/utils/date';
import { ProfileService } from './profile.service';

/** Meu perfil (USR-01): dados da conta, atualização de nome e troca de senha com revogação de sessões. */
@Component({
  selector: 'app-profile',
  imports: [
    ReactiveFormsModule,
    MatCardModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './profile.html',
  styleUrl: './profile.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Profile implements OnInit {
  private readonly profileService = inject(ProfileService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly mismatchMatcher = passwordMismatchErrorStateMatcher;
  protected readonly loading = signal(true);
  protected readonly loadError = signal<string | null>(null);
  protected readonly profile = signal<UserProfile | null>(null);

  protected readonly savingProfile = signal(false);
  protected readonly profileError = signal<string | null>(null);
  protected readonly profileFieldErrors = signal<Record<string, string>>({});

  protected readonly savingPassword = signal(false);
  protected readonly passwordError = signal<string | null>(null);
  protected readonly passwordFieldErrors = signal<Record<string, string>>({});
  protected readonly hidePassword = signal(true);

  protected readonly profileForm = new FormGroup({
    name: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(120)],
    }),
  });

  protected readonly passwordForm = new FormGroup(
    {
      currentPassword: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required],
      }),
      newPassword: new FormControl('', {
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

  private readonly newPasswordValue = toSignal(
    this.passwordForm.controls.newPassword.valueChanges,
    { initialValue: '' },
  );
  protected readonly requirements = computed(() => passwordRequirements(this.newPasswordValue()));
  protected readonly formattedLastLogin = computed(() =>
    formatDateTime(this.profile()?.lastLoginAt),
  );
  protected readonly formattedCreatedAt = computed(() => formatDateTime(this.profile()?.createdAt));

  ngOnInit(): void {
    this.loadProfile();
  }

  protected loadProfile(): void {
    this.loading.set(true);
    this.loadError.set(null);
    this.profileService
      .getProfile()
      .pipe(
        finalize(() => this.loading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (profile) => {
          this.profile.set(profile);
          this.profileForm.controls.name.setValue(profile.name);
        },
        error: (error: unknown) => {
          this.loadError.set(normalizeProblem(error).message);
        },
      });
  }

  protected togglePassword(): void {
    this.hidePassword.update((hidden) => !hidden);
  }

  protected saveProfile(): void {
    if (this.savingProfile()) {
      return;
    }
    this.profileForm.markAllAsTouched();
    this.profileError.set(null);
    this.profileFieldErrors.set({});
    applyServerFieldErrors(this.profileForm, {});
    if (this.profileForm.invalid) {
      return;
    }
    this.savingProfile.set(true);
    this.profileService
      .updateProfile(this.profileForm.controls.name.value)
      .pipe(
        finalize(() => this.savingProfile.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (updated) => {
          this.profile.set(updated);
          this.profileForm.controls.name.setValue(updated.name);
          this.profileForm.markAsPristine();
          this.auth.updateUserName(updated.name);
          this.notifications.success('Perfil atualizado com sucesso.');
        },
        error: (error: unknown) => {
          const state = toFormErrorState(error, this.profileForm);
          applyServerFieldErrors(this.profileForm, state.fieldErrors);
          this.profileFieldErrors.set(state.fieldErrors);
          this.profileError.set(state.formError);
        },
      });
  }

  protected changePassword(): void {
    if (this.savingPassword()) {
      return;
    }
    this.passwordForm.markAllAsTouched();
    this.passwordError.set(null);
    this.passwordFieldErrors.set({});
    applyServerFieldErrors(this.passwordForm, {});
    if (this.passwordForm.invalid) {
      return;
    }
    this.savingPassword.set(true);
    const value = this.passwordForm.getRawValue();
    this.profileService
      .changePassword(value.currentPassword, value.newPassword)
      .pipe(
        finalize(() => this.savingPassword.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: () => {
          this.passwordForm.reset();
          // O backend revoga todas as sessões; o usuário entra novamente com a nova senha.
          this.auth.clearSession();
          void this.router.navigate(['/login'], { queryParams: { passwordChanged: 1 } });
        },
        error: (error: unknown) => {
          const state = toFormErrorState(error, this.passwordForm);
          applyServerFieldErrors(this.passwordForm, state.fieldErrors);
          this.passwordFieldErrors.set(state.fieldErrors);
          this.passwordError.set(state.formError);
        },
      });
  }
}
