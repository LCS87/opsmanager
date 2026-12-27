/** Erro sintético emitido quando a renovação do token falha e a sessão precisa ser encerrada. */
export class SessionExpiredError extends Error {
  constructor(message = 'Sua sessão expirou. Entre novamente.') {
    super(message);
    this.name = 'SessionExpiredError';
  }
}
