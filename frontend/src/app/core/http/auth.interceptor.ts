import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';
import { AuthService } from '../auth/auth.service';
import { SKIP_AUTH, SKIP_REFRESH } from './http-context';
import { SessionExpiredError } from './session-expired.error';

function isApiRequest(url: string): boolean {
  return url.startsWith('/api/');
}

/** Rotas de autenticação que nunca recebem Bearer (públicas). */
function isPublicAuthRequest(url: string): boolean {
  return (
    url.includes('/api/v1/auth/login') ||
    url.includes('/api/v1/auth/register') ||
    url.includes('/api/v1/auth/refresh') ||
    /\/api\/v1\/invitations\/[^/]+\/accept/.test(url)
  );
}

function isAuthEndpoint(url: string): boolean {
  return url.includes('/api/v1/auth/');
}

/**
 * Anexa o access token às requisições da API e, em caso de 401, renova o token uma única vez
 * (single-flight no AuthService) e repete a requisição original. Se a renovação falhar, encerra a
 * sessão local, redireciona para o login e sinaliza SessionExpiredError ao errorInterceptor.
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  if (
    !isApiRequest(request.url) ||
    request.context.get(SKIP_AUTH) ||
    isPublicAuthRequest(request.url)
  ) {
    return next(request);
  }

  const auth = inject(AuthService);
  const router = inject(Router);

  return next(withBearer(request, auth)).pipe(
    catchError((error: unknown) => {
      const unauthorized = error instanceof HttpErrorResponse && error.status === 401;
      const canRefresh =
        unauthorized &&
        !request.context.get(SKIP_REFRESH) &&
        !isAuthEndpoint(request.url) &&
        auth.refreshTokenPresent();

      if (!canRefresh) {
        return throwError(() => error);
      }

      return auth.refreshAccessToken().pipe(
        switchMap((token) => next(withBearer(request, auth, token))),
        catchError(() => {
          const returnUrl = router.url;
          auth.clearSession();
          const queryParams: Record<string, string | number> = { sessionExpired: 1 };
          if (returnUrl && returnUrl !== '/' && !returnUrl.startsWith('/login')) {
            queryParams['returnUrl'] = returnUrl;
          }
          void router.navigate(['/login'], { queryParams });
          return throwError(() => new SessionExpiredError('Sua sessão expirou. Entre novamente.'));
        }),
      );
    }),
  );
};

function withBearer(
  request: HttpRequest<unknown>,
  auth: AuthService,
  explicitToken?: string,
): HttpRequest<unknown> {
  const token = explicitToken ?? auth.accessToken();
  if (!token) {
    return request;
  }
  return request.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
}
