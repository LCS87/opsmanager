package com.opsmanager.shared.application.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Exceções da camada de aplicação traduzidas pelo handler global para ProblemDetail. */
class SharedExceptionsTest {

    @Test
    void excecoesPreservamMensagem() {
        assertThat(new AccountLockedException("bloqueada")).hasMessage("bloqueada");
        assertThat(new BusinessRuleException("regra")).hasMessage("regra");
        assertThat(new ConflictException("conflito")).hasMessage("conflito");
        assertThat(new InvalidCredentialsException("credenciais")).hasMessage("credenciais");
        assertThat(new ResourceNotFoundException("nao encontrado")).hasMessage("nao encontrado");
        assertThat(new TooManyRequestsException("limite")).hasMessage("limite");
        assertThat(new UnauthenticatedException("nao autenticado")).hasMessage("nao autenticado");
        assertThat(new UnprocessableEntityException("inativo")).hasMessage("inativo");
    }

    @Test
    void serviceUnavailablePreservaMensagemECausa() {
        Throwable cause = new IllegalStateException("redis fora");
        ServiceUnavailableException exception =
                new ServiceUnavailableException("indisponivel", cause);

        assertThat(exception).hasMessage("indisponivel").hasCause(cause);
        assertThat(new ServiceUnavailableException("indisponivel"))
                .hasMessage("indisponivel")
                .hasNoCause();
    }
}
