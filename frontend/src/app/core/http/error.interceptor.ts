import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { NotificationService } from '../notifications/notification.service';
import { SKIP_ERROR_TOAST } from './http-context';
import { normalizeProblem } from './problem-detail';
import { SessionExpiredError } from './session-expired.error';

/**
 * Converte erros ProblemDetail (RFC 9457) em toasts amigáveis. Deve ser registrado ANTES do
 * authInterceptor para observar apenas o erro final (depois de uma eventual renovação de token).
 */
export const errorInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith('/api/')) {
    return next(request);
  }
  const notifications = inject(NotificationService);

  return next(request).pipe(
    catchError((error: unknown) => {
      if (error instanceof SessionExpiredError) {
        notifications.error(error.message);
        return throwError(() => error);
      }
      if (error instanceof HttpErrorResponse && !request.context.get(SKIP_ERROR_TOAST)) {
        notifications.error(normalizeProblem(error).message);
      }
      return throwError(() => error);
    }),
  );
};
