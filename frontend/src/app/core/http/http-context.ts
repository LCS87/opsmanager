import { HttpContext, HttpContextToken } from '@angular/common/http';

/** Não envia o access token nem tenta renová-lo (rotas públicas de autenticação). */
export const SKIP_AUTH = new HttpContextToken<boolean>(() => false);

/** Não dispara toast automático de erro (o formulário/componente trata a falha). */
export const SKIP_ERROR_TOAST = new HttpContextToken<boolean>(() => false);

/** Não tenta renovar a sessão em caso de 401. */
export const SKIP_REFRESH = new HttpContextToken<boolean>(() => false);

/** Contexto para chamadas públicas de autenticação feitas pelo próprio AuthService. */
export function silentAuthContext(): HttpContext {
  return new HttpContext().set(SKIP_AUTH, true).set(SKIP_ERROR_TOAST, true).set(SKIP_REFRESH, true);
}

/** Contexto para chamadas autenticadas que tratam o erro localmente (ex.: logout, /auth/me). */
export function silentAuthenticatedContext(): HttpContext {
  return new HttpContext().set(SKIP_ERROR_TOAST, true).set(SKIP_REFRESH, true);
}
