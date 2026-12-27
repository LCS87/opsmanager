import { FormControl, FormGroup } from '@angular/forms';
import { safeReturnUrl } from './return-url';
import {
  emailValidator,
  isRole,
  isStrongPassword,
  isValidDocument,
  optionalDocumentValidator,
  passwordRequirements,
  passwordsMatchValidator,
  strongPasswordValidator,
} from './validators';

describe('validators e utilitários de autenticação', () => {
  it('valida a política de senha (10–128, maiúscula, minúscula, número e especial)', () => {
    expect(isStrongPassword('Password#1')).toBe(true);
    expect(isStrongPassword('SenhaMuitoForte@2026')).toBe(true);
    expect(isStrongPassword('short#1A')).toBe(false);
    expect(isStrongPassword('password#1')).toBe(false);
    expect(isStrongPassword('PASSWORD#1')).toBe(false);
    expect(isStrongPassword('Password##')).toBe(false);
    expect(isStrongPassword('Password12')).toBe(false);
    expect(isStrongPassword('A1#' + 'a'.repeat(130))).toBe(false);
    expect(isStrongPassword(null)).toBe(false);
    expect(strongPasswordValidator(new FormControl('fraca'))).toEqual({ strongPassword: true });
    expect(strongPasswordValidator(new FormControl('Password#1'))).toBeNull();
  });

  it('monta o checklist de requisitos da senha', () => {
    expect(passwordRequirements('').every((item) => !item.met)).toBe(true);
    const requirements = passwordRequirements('Password#1');
    expect(requirements.every((item) => item.met)).toBe(true);
    const missingSpecial = passwordRequirements('Password12');
    expect(missingSpecial.find((item) => item.key === 'special')?.met).toBe(false);
    expect(missingSpecial.find((item) => item.key === 'digit')?.met).toBe(true);
    expect(passwordRequirements(null).every((item) => !item.met)).toBe(true);
  });

  it('valida CPF e CNPJ pelos dígitos verificadores', () => {
    expect(isValidDocument('529.982.247-25')).toBe(true);
    expect(isValidDocument('11144477735')).toBe(true);
    expect(isValidDocument('11.222.333/0001-81')).toBe(true);
    expect(isValidDocument('11444777000161')).toBe(true);

    expect(isValidDocument('529.982.247-26')).toBe(false);
    expect(isValidDocument('111.111.111-11')).toBe(false);
    expect(isValidDocument('11.222.333/0001-82')).toBe(false);
    expect(isValidDocument('00.000.000/0000-00')).toBe(false);
    expect(isValidDocument('123')).toBe(false);
    expect(isValidDocument('')).toBe(false);
    expect(isValidDocument(null)).toBe(false);
  });

  it('aceita documento vazio como opcional e rejeita inválido', () => {
    expect(optionalDocumentValidator(new FormControl(''))).toBeNull();
    expect(optionalDocumentValidator(new FormControl('   '))).toBeNull();
    expect(optionalDocumentValidator(new FormControl('52998224725'))).toBeNull();
    expect(optionalDocumentValidator(new FormControl('123'))).toEqual({ document: true });
  });

  it('valida confirmação de senha no grupo', () => {
    const build = (password: string, confirmPassword: string) =>
      new FormGroup(
        { password: new FormControl(password), confirmPassword: new FormControl(confirmPassword) },
        { validators: passwordsMatchValidator },
      );
    expect(build('Password#1', 'Password#1').errors).toBeNull();
    expect(build('Password#1', '').errors).toBeNull();
    expect(build('Password#1', 'Outra#1234').errors).toEqual({ passwordMismatch: true });
  });

  it('valida e-mail e reconhece papéis', () => {
    expect(emailValidator(new FormControl(''))).toBeNull();
    expect(emailValidator(new FormControl('ana@example.com'))).toBeNull();
    expect(emailValidator(new FormControl('ana@example'))).toEqual({ email: true });
    expect(emailValidator(new FormControl('sem-arroba.com'))).toEqual({ email: true });

    expect(isRole('ORG_ADMIN')).toBe(true);
    expect(isRole('AUDITOR')).toBe(true);
    expect(isRole('SUPER_USER')).toBe(false);
    expect(isRole(null)).toBe(false);
  });

  it('sanitiza returnUrl contra open redirect e loops', () => {
    expect(safeReturnUrl('/app/membros?page=2')).toBe('/app/membros?page=2');
    expect(safeReturnUrl(null)).toBe('/app');
    expect(safeReturnUrl('')).toBe('/app');
    expect(safeReturnUrl('/')).toBe('/app');
    expect(safeReturnUrl('https://evil.example')).toBe('/app');
    expect(safeReturnUrl('//evil.example')).toBe('/app');
    expect(safeReturnUrl('/\\evil')).toBe('/app');
    expect(safeReturnUrl('/login?x=1')).toBe('/app');
    expect(safeReturnUrl('/register')).toBe('/app');
  });
});
