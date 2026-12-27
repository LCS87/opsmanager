import { HttpErrorResponse } from '@angular/common/http';
import { errorMessage, normalizeProblem } from './problem-detail';

describe('normalizeProblem', () => {
  it('extrai detail, code e erros de campo de um ProblemDetail RFC 9457', () => {
    const error = new HttpErrorResponse({
      status: 400,
      error: {
        type: 'https://opsmanager.dev/problems/validation-error',
        title: 'Erro de validação',
        status: 400,
        detail: 'Um ou mais campos estão inválidos.',
        code: 'VALIDATION_ERROR',
        traceId: 'abc-123',
        errors: [
          { field: 'email', message: 'deve ser um e-mail válido' },
          { field: 'email', message: 'mensagem duplicada ignorada' },
          { field: 'password', message: 'é obrigatório' },
          { field: 123, message: 'inválido' },
          'nao-e-objeto',
        ],
      },
    });

    const problem = normalizeProblem(error);

    expect(problem.message).toBe('Um ou mais campos estão inválidos.');
    expect(problem.code).toBe('VALIDATION_ERROR');
    expect(problem.status).toBe(400);
    expect(problem.errors).toHaveLength(3);
    expect(problem.fieldErrors).toEqual({
      email: 'deve ser um e-mail válido',
      password: 'é obrigatório',
    });
  });

  it('usa title quando detail está ausente e fallback quando o corpo não é ProblemDetail', () => {
    const withTitle = new HttpErrorResponse({
      status: 409,
      error: { title: 'Conflito', code: 'CONFLICT' },
    });
    expect(normalizeProblem(withTitle).message).toBe('Conflito');
    expect(normalizeProblem(withTitle).code).toBe('CONFLICT');

    const withText = new HttpErrorResponse({
      status: 404,
      error: 'texto puro',
      statusText: 'Not Found',
    });
    const fallback = normalizeProblem(withText);
    expect(fallback.message).toBe('Recurso não encontrado.');
    expect(fallback.code).toBeNull();
    expect(fallback.fieldErrors).toEqual({});
  });

  it('trata status 0 (sem conexão) e status desconhecido', () => {
    const offline = normalizeProblem(
      new HttpErrorResponse({ status: 0, error: new ProgressEvent('error') }),
    );
    expect(offline.status).toBe(0);
    expect(offline.message).toContain('Não foi possível conectar ao servidor');

    const teapot = normalizeProblem(new HttpErrorResponse({ status: 418, error: {} }));
    expect(teapot.message).toBe('Ocorreu um erro inesperado. Tente novamente.');
  });

  it('ignora detail em branco e cai para o fallback do status', () => {
    const blank = normalizeProblem(
      new HttpErrorResponse({ status: 503, error: { detail: '   ', title: '' } }),
    );
    expect(blank.message).toBe('Serviço indisponível no momento. Tente novamente em instantes.');
  });

  it('lida com erros que não são HttpErrorResponse', () => {
    const problem = normalizeProblem(new Error('boom'));
    expect(problem.status).toBe(0);
    expect(problem.message).toBe('Ocorreu um erro inesperado. Tente novamente.');
    expect(errorMessage(new Error('boom'))).toBe(problem.message);
  });
});
