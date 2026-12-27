import { AbstractControl, ValidationErrors, Validators } from '@angular/forms';
import { Role } from '../models/api.models';

/** Política de senha espelhada do backend (docs/05): 10–128, maiúscula, minúscula, número e especial. */
export const PASSWORD_MIN_LENGTH = 10;
export const PASSWORD_MAX_LENGTH = 128;

export function isStrongPassword(value: string | null | undefined): boolean {
  if (!value || value.length < PASSWORD_MIN_LENGTH || value.length > PASSWORD_MAX_LENGTH) {
    return false;
  }
  return (
    /[A-Z]/.test(value) && /[a-z]/.test(value) && /\d/.test(value) && /[^A-Za-z0-9\s]/.test(value)
  );
}

export function strongPasswordValidator(control: AbstractControl): ValidationErrors | null {
  const value = control.value as string | null;
  return isStrongPassword(value) ? null : { strongPassword: true };
}

export interface PasswordRequirement {
  key: string;
  label: string;
  met: boolean;
}

/** Checklist visual dos requisitos da política de senha. */
export function passwordRequirements(value: string | null | undefined): PasswordRequirement[] {
  const candidate = value ?? '';
  return [
    {
      key: 'length',
      label: `Entre ${PASSWORD_MIN_LENGTH} e ${PASSWORD_MAX_LENGTH} caracteres`,
      met: candidate.length >= PASSWORD_MIN_LENGTH && candidate.length <= PASSWORD_MAX_LENGTH,
    },
    { key: 'upper', label: 'Uma letra maiúscula', met: /[A-Z]/.test(candidate) },
    { key: 'lower', label: 'Uma letra minúscula', met: /[a-z]/.test(candidate) },
    { key: 'digit', label: 'Um número', met: /\d/.test(candidate) },
    {
      key: 'special',
      label: 'Um caractere especial',
      met: /[^A-Za-z0-9\s]/.test(candidate),
    },
  ];
}

/** Valida CPF (11 dígitos) ou CNPJ (14 dígitos) pelos dígitos verificadores. */
export function isValidDocument(raw: string | null | undefined): boolean {
  if (!raw) {
    return false;
  }
  const digits = raw.replace(/\D/g, '');
  if (digits.length === 11) {
    return isValidCpf(digits);
  }
  if (digits.length === 14) {
    return isValidCnpj(digits);
  }
  return false;
}

function isValidCpf(cpf: string): boolean {
  if (/^(\d)\1{10}$/.test(cpf)) {
    return false;
  }
  const first = cpfDigit(cpf.slice(0, 9), 10);
  const second = cpfDigit(cpf.slice(0, 9) + first, 11);
  return cpf[9] === String(first) && cpf[10] === String(second);
}

function cpfDigit(base: string, initialWeight: number): number {
  let sum = 0;
  for (let i = 0; i < base.length; i++) {
    sum += Number(base[i]) * (initialWeight - i);
  }
  const remainder = sum % 11;
  return remainder < 2 ? 0 : 11 - remainder;
}

function isValidCnpj(cnpj: string): boolean {
  if (/^(\d)\1{13}$/.test(cnpj)) {
    return false;
  }
  const first = cnpjDigit(cnpj.slice(0, 12), [5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2]);
  const second = cnpjDigit(cnpj.slice(0, 12) + first, [6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2]);
  return cnpj[12] === String(first) && cnpj[13] === String(second);
}

function cnpjDigit(base: string, weights: number[]): number {
  let sum = 0;
  for (let i = 0; i < base.length; i++) {
    sum += Number(base[i]) * weights[i];
  }
  const remainder = sum % 11;
  return remainder < 2 ? 0 : 11 - remainder;
}

/** Documento opcional: vazio é válido; preenchido precisa ser CPF/CNPJ válido. */
export function optionalDocumentValidator(control: AbstractControl): ValidationErrors | null {
  const value = (control.value as string | null)?.trim();
  if (!value) {
    return null;
  }
  return isValidDocument(value) ? null : { document: true };
}

/**
 * Validador de grupo: confirmação de senha precisa ser igual ao campo de senha
 * (`password` em cadastro/convite, `newPassword` na troca de senha).
 */
export function passwordsMatchValidator(group: AbstractControl): ValidationErrors | null {
  const passwordControl = group.get('password') ?? group.get('newPassword');
  const password = passwordControl?.value as string | null;
  const confirmation = group.get('confirmPassword')?.value as string | null;
  if (!confirmation) {
    return null;
  }
  return password === confirmation ? null : { passwordMismatch: true };
}

/** Valida e-mail básico (mesmo critério do @Email do backend: formato com @ e domínio). */
export function emailValidator(control: AbstractControl): ValidationErrors | null {
  const value = (control.value as string | null)?.trim();
  if (!value) {
    return null;
  }
  const valid = /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value);
  return valid ? null : { email: true };
}

export const EMAIL_VALIDATORS = [Validators.required, Validators.maxLength(160), emailValidator];

export const ROLE_VALIDATION_HINT =
  'Use ao menos 10 caracteres, com letra maiúscula, letra minúscula, número e caractere especial.';

/** Normaliza papel inválido vindo de rota/dados para evitar cast inseguro. */
export function isRole(value: unknown): value is Role {
  return (
    value === 'ORG_ADMIN' ||
    value === 'MANAGER' ||
    value === 'AGENT' ||
    value === 'REQUESTER' ||
    value === 'AUDITOR'
  );
}
