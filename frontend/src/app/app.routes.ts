import { Routes } from '@angular/router';
import { authGuard, guestGuard } from './core/auth/auth.guard';
import { ROUTE_ROLES } from './core/auth/permissions';
import { roleGuard } from './core/auth/role.guard';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: 'OpsManager - Gestão Operacional',
    loadComponent: () => import('./features/home/home').then((m) => m.Home),
  },
  {
    path: '',
    loadComponent: () => import('./layout/auth-layout/auth-layout').then((m) => m.AuthLayout),
    children: [
      {
        path: 'login',
        title: 'Entrar | OpsManager',
        canActivate: [guestGuard],
        loadComponent: () => import('./features/auth/login/login').then((m) => m.Login),
      },
      {
        path: 'register',
        title: 'Criar conta | OpsManager',
        canActivate: [guestGuard],
        loadComponent: () => import('./features/auth/register/register').then((m) => m.Register),
      },
      {
        path: 'invitations/:token/accept',
        title: 'Aceitar convite | OpsManager',
        loadComponent: () =>
          import('./features/auth/accept-invitation/accept-invitation').then(
            (m) => m.AcceptInvitation,
          ),
      },
    ],
  },
  {
    path: 'app',
    loadComponent: () => import('./layout/shell/shell').then((m) => m.Shell),
    canActivate: [authGuard],
    children: [
      {
        path: '',
        title: 'Painel | OpsManager',
        loadComponent: () => import('./features/dashboard/dashboard').then((m) => m.Dashboard),
      },
      {
        path: 'perfil',
        title: 'Meu perfil | OpsManager',
        loadComponent: () => import('./features/profile/profile').then((m) => m.Profile),
      },
      {
        path: 'departamentos',
        title: 'Departamentos | OpsManager',
        loadComponent: () =>
          import('./features/admin/departments/departments').then((m) => m.Departments),
      },
      {
        path: 'configuracoes',
        title: 'Configurações | OpsManager',
        loadComponent: () => import('./features/admin/settings/settings').then((m) => m.Settings),
      },
      {
        path: 'sla',
        title: 'Políticas de SLA | OpsManager',
        loadComponent: () =>
          import('./features/admin/sla-policies/sla-policies').then((m) => m.SlaPolicies),
      },
      {
        path: 'membros',
        title: 'Membros | OpsManager',
        canActivate: [roleGuard],
        data: { roles: ROUTE_ROLES.members },
        loadComponent: () => import('./features/admin/members/members').then((m) => m.Members),
      },
      {
        path: 'convites',
        title: 'Convites | OpsManager',
        canActivate: [roleGuard],
        data: { roles: ROUTE_ROLES.invitations },
        loadComponent: () =>
          import('./features/admin/invitations/invitations').then((m) => m.Invitations),
      },
      {
        path: 'auditoria',
        title: 'Auditoria | OpsManager',
        canActivate: [roleGuard],
        data: { roles: ROUTE_ROLES.audit },
        loadComponent: () => import('./features/admin/audit/audit').then((m) => m.AuditLogs),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
