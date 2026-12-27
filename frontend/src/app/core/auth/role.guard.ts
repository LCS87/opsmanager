import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { NotificationService } from '../notifications/notification.service';
import { Role } from '../models/api.models';
import { AuthService } from './auth.service';

/** Restringe rotas administrativas aos papéis declarados em route.data.roles. */
export const roleGuard: CanActivateFn = (route) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (!auth.isAuthenticated()) {
    return router.createUrlTree(['/login']);
  }
  const roles = route.data['roles'] as readonly Role[] | undefined;
  if (auth.hasAnyRole(roles)) {
    return true;
  }
  inject(NotificationService).error('Você não tem permissão para acessar esta página.');
  return router.createUrlTree(['/app']);
};
