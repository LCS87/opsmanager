import { HttpErrorResponse } from '@angular/common/http';
import { FieldViolation, ProblemDetail } from '../models/api.models';

export interface NormalizedProblem {
  /** Mensagem amigável para exibição (toast ou banner). */
  message: string;
  /** Código de erro da API (ex.: INVALID_CREDENTIALS), quando disponível. */
  code: string | null;
  /** Violações de campo (VALIDAÇÃO_ERROR) no formato campo → primeira mensagem. */
  fieldErrors: Record<string, string>;
  errors: FieldViolation[];
  status: number;
}

const FALLBACK_BY_STATUS: Record<number, string> = {
  0: 'Não foi possível conectar ao servidor. Verifique sua conexão e tente novamente.',
  400: 'Dados inválidos. Revise as informações e tente novamente.',
  401: 'Não foi possível autenticar a solicitação.',
  403: 'Você não tem permissão para realizar esta operação.',
  404: 'Recurso não encontrado.',
  405: 'Operação não suportada.',
  409: 'Os dados informados conflitam com registros existentes.',
  422: 'Os dados informados não puderam ser processados.',
  423: 'Conta temporariamente bloqueada. Tente novamente mais tarde.',
  429: 'Muitas requisições. Aguarde alguns instantes e tente novamente.',
  500: 'Erro interno inesperado. Tente novamente mais tarde.',
  503: 'Serviço indisponível no momento. Tente novamente em instantes.',
};

function isProblemDetail(value: unknown): value is ProblemDetail {
  return typeof value === 'object' && value !== null;
}

function isViolation(value: unknown): value is FieldViolation {
  if (typeof value !== 'object' || value === null) {
    return false;
  }
  const candidate = value as Record<string, unknown>;
  return typeof candidate['field'] === 'string' && typeof candidate['message'] === 'string';
}

/** Converte um erro HTTP no contrato RFC 9457 do backend em uma mensagem exibível. */
export function normalizeProblem(error: unknown): NormalizedProblem {
  if (!(error instanceof HttpErrorResponse)) {
    return {
      message: 'Ocorreu um erro inesperado. Tente novamente.',
      code: null,
      fieldErrors: {},
      errors: [],
      status: 0,
    };
  }

  const status = error.status;
  const fallback = FALLBACK_BY_STATUS[status] ?? 'Ocorreu um erro inesperado. Tente novamente.';

  if (status === 0) {
    return { message: fallback, code: null, fieldErrors: {}, errors: [], status };
  }

  const body: unknown = error.error;
  const problem: ProblemDetail = isProblemDetail(body) ? body : {};
  const errors = Array.isArray(problem.errors) ? problem.errors.filter(isViolation) : [];
  const fieldErrors: Record<string, string> = {};
  for (const violation of errors) {
    if (!(violation.field in fieldErrors)) {
      fieldErrors[violation.field] = violation.message;
    }
  }

  const detail =
    typeof problem.detail === 'string' && problem.detail.trim() ? problem.detail : null;
  const title = typeof problem.title === 'string' && problem.title.trim() ? problem.title : null;
  const message = detail ?? title ?? fallback;

  return {
    message,
    code: typeof problem.code === 'string' ? problem.code : null,
    fieldErrors,
    errors,
    status,
  };
}

/** Mensagem resumida de um erro para uso em formulários (sem o detalhe genérico de validação). */
export function errorMessage(error: unknown): string {
  return normalizeProblem(error).message;
}
