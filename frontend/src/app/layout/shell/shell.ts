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
import { MatDividerModule } from '@angular/material/divider';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatMenuModule } from '@angular/material/menu';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { ROLE_LABELS } from '../../core/auth/permissions';
import { OrganizationSummary, Role } from '../../core/models/api.models';
import { NotificationService } from '../../core/notifications/notification.service';

interface NavItem {
  label: string;
  icon: string;
  route: string;
  exact?: boolean;
}

/** Shell autenticado: sidenav por papel, topbar com seletor de organização e menu do usuário. */
@Component({
  selector: 'app-shell',
  imports: [
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    MatSidenavModule,
    MatToolbarModule,
    MatListModule,
    MatIconModule,
    MatButtonModule,
    MatMenuModule,
    MatDividerModule,
  ],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Shell {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly user = this.auth.user;
  protected readonly activeOrganization = this.auth.activeOrganization;
  protected readonly organizations = this.auth.organizations;
  protected readonly capabilities = this.auth.capabilities;
  protected readonly sidenavOpened = signal(true);
  protected readonly switching = signal(false);

  protected readonly roleLabel = computed(() => this.labelFor(this.auth.role()));
  protected readonly initials = computed(() => initialsOf(this.user()?.name ?? ''));

  protected readonly navItems = computed<NavItem[]>(() => {
    const caps = this.capabilities();
    const items: NavItem[] = [
      { label: 'Painel', icon: 'dashboard', route: '/app', exact: true },
      { label: 'Departamentos', icon: 'apartment', route: '/app/departamentos' },
      { label: 'Configurações', icon: 'settings', route: '/app/configuracoes' },
      { label: 'Políticas de SLA', icon: 'timer', route: '/app/sla' },
    ];
    if (caps.viewMembers) {
      items.push({ label: 'Membros', icon: 'group', route: '/app/membros' });
    }
    if (caps.manageInvitations) {
      items.push({ label: 'Convites', icon: 'mail', route: '/app/convites' });
    }
    if (caps.viewAudit) {
      items.push({ label: 'Auditoria', icon: 'history', route: '/app/auditoria' });
    }
    items.push({ label: 'Meu perfil', icon: 'person', route: '/app/perfil' });
    return items;
  });

  protected toggleSidenav(): void {
    this.sidenavOpened.update((opened) => !opened);
  }

  protected labelFor(role: Role | null | undefined): string {
    return role ? ROLE_LABELS[role] : '';
  }

  protected switchOrganization(organization: OrganizationSummary): void {
    if (organization.id === this.activeOrganization()?.id || this.switching()) {
      return;
    }
    this.switching.set(true);
    this.auth
      .switchOrganization(organization.id)
      .pipe(
        finalize(() => this.switching.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (response) => {
          this.notifications.success(`Organização ativa: ${response.activeOrganization.name}`);
          void this.router.navigateByUrl('/app');
        },
        error: () => {
          // O errorInterceptor já exibiu o toast com o ProblemDetail.
        },
      });
  }

  protected openProfile(): void {
    void this.router.navigate(['/app/perfil']);
  }

  protected logout(): void {
    this.auth
      .logout()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => {
        this.notifications.info('Sessão encerrada.');
        void this.router.navigate(['/login']);
      });
  }
}

function initialsOf(name: string): string {
  const parts = name
    .trim()
    .split(/\s+/)
    .filter((part) => part.length > 0);
  if (parts.length === 0) {
    return '?';
  }
  const first = parts[0][0] ?? '';
  const last = parts.length > 1 ? (parts[parts.length - 1][0] ?? '') : '';
  return (first + last).toUpperCase();
}
