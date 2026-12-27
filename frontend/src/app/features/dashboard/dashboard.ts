import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { ROLE_LABELS } from '../../core/auth/permissions';

interface QuickAction {
  label: string;
  description: string;
  icon: string;
  route: string;
}

/** Painel inicial do M1: resumo da sessão e atalhos coerentes com o papel do usuário. */
@Component({
  selector: 'app-dashboard',
  imports: [MatCardModule, MatButtonModule, MatIconModule, RouterLink],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Dashboard {
  private readonly auth = inject(AuthService);

  protected readonly user = this.auth.user;
  protected readonly activeOrganization = this.auth.activeOrganization;
  protected readonly organizations = this.auth.organizations;
  protected readonly roleLabel = computed(() => {
    const role = this.auth.role();
    return role ? ROLE_LABELS[role] : '';
  });
  protected readonly firstName = computed(() => this.user()?.name.trim().split(/\s+/)[0] ?? '');

  protected readonly actions = computed<QuickAction[]>(() => {
    const caps = this.auth.capabilities();
    const actions: QuickAction[] = [];
    if (caps.manageInvitations) {
      actions.push({
        label: 'Convites',
        description: 'Convide pessoas por e-mail e acompanhe o status dos convites.',
        icon: 'mail',
        route: '/app/convites',
      });
    }
    if (caps.viewMembers) {
      actions.push({
        label: 'Membros',
        description: 'Consulte a equipe, papéis, departamentos e status de acesso.',
        icon: 'group',
        route: '/app/membros',
      });
    }
    actions.push({
      label: 'Departamentos',
      description: 'Organize a estrutura da organização e consulte os departamentos.',
      icon: 'apartment',
      route: '/app/departamentos',
    });
    if (caps.manageSla) {
      actions.push({
        label: 'Políticas de SLA',
        description: 'Defina prazos de resposta e resolução por prioridade.',
        icon: 'timer',
        route: '/app/sla',
      });
    }
    if (caps.manageOrganization) {
      actions.push({
        label: 'Configurações',
        description: 'Atualize nome, documento e fuso horário da organização.',
        icon: 'settings',
        route: '/app/configuracoes',
      });
    }
    if (caps.viewAudit) {
      actions.push({
        label: 'Auditoria',
        description: 'Investigue ações sensíveis registradas na trilha de auditoria.',
        icon: 'history',
        route: '/app/auditoria',
      });
    }
    actions.push({
      label: 'Meu perfil',
      description: 'Atualize seu nome e troque sua senha com segurança.',
      icon: 'person',
      route: '/app/perfil',
    });
    return actions;
  });
}
