import { FormControl, FormGroup, FormGroupDirective, NgForm } from '@angular/forms';
import { ErrorStateMatcher } from '@angular/material/core';
import { normalizeProblem } from '../http/problem-detail';

export interface FormErrorState {
  /** Mensagem geral exibida em banner (erros sem campo ou de negócio). */
  formError: string | null;
  /** Mensagens por campo conhecido do formulário. */
  fieldErrors: Record<string, string>;
}

/** Traduz um erro HTTP do backend para o estado de erros de um formulário reativo. */
export function toFormErrorState(error: unknown, form: FormGroup): FormErrorState {
  const problem = normalizeProblem(error);
  const fieldErrors: Record<string, string> = {};
  let unmapped = false;
  for (const [field, message] of Object.entries(problem.fieldErrors)) {
    if (form.get(field)) {
      fieldErrors[field] = message;
    } else {
      unmapped = true;
    }
  }
  const hasFieldErrors = Object.keys(fieldErrors).length > 0;
  const formError = !hasFieldErrors || unmapped ? problem.message : null;
  return { formError, fieldErrors };
}

/**
 * Escolhe a mensagem do banner: usa a mensagem do backend (erros de negócio/campos desconhecidos)
 * ou o fallback apenas quando não há erros de campo mapeados nos campos do formulário.
 */
export function formErrorBanner(state: FormErrorState, fallback: string): string | null {
  if (state.formError) {
    return state.formError;
  }
  return Object.keys(state.fieldErrors).length === 0 ? fallback : null;
}

/**
 * Marca os controles com erro de validação do backend (erro sintético `server`) para que o
 * `mat-error` do campo seja exibido, e limpa marcações anteriores. Campos desconhecidos são
 * ignorados (já tratados no banner por `toFormErrorState`).
 */
export function applyServerFieldErrors(form: FormGroup, fieldErrors: Record<string, string>): void {
  for (const name of Object.keys(form.controls)) {
    const control = form.controls[name];
    if (control.hasError('server')) {
      control.setErrors(null);
      control.updateValueAndValidity({ emitEvent: false });
    }
  }
  for (const field of Object.keys(fieldErrors)) {
    const control = form.get(field);
    if (control) {
      control.setErrors({ ...(control.errors ?? {}), server: true });
      control.markAsTouched();
    }
  }
}

/**
 * ErrorStateMatcher para o campo "confirmar senha": exibe o erro mesmo quando o erro
 * `passwordMismatch` pertence ao grupo e não ao próprio controle.
 */
export const passwordMismatchErrorStateMatcher: ErrorStateMatcher = {
  isErrorState(control: FormControl | null, form: FormGroupDirective | NgForm | null): boolean {
    if (!control) {
      return false;
    }
    const mismatch = !!control.parent?.hasError('passwordMismatch');
    const showable = control.touched || control.dirty || !!form?.submitted;
    return (control.invalid || mismatch) && showable;
  },
};
