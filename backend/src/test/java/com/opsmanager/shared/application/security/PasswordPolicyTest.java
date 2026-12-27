package com.opsmanager.shared.application.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.opsmanager.shared.application.exception.BusinessRuleException;
import org.junit.jupiter.api.Test;

/** Política de senha forte (docs/05, seção 2). */
class PasswordPolicyTest {

    @Test
    void aceitaSenhaComTodosOsRequisitosNosLimitesDeTamanho() {
        assertThat(PasswordPolicy.isValid("SenhaForte!2026")).isTrue();
        // Exatamente 10 caracteres.
        assertThat(PasswordPolicy.isValid("Abcdefg1!x")).isTrue();
        // Exatamente 128 caracteres.
        assertThat(PasswordPolicy.isValid("Aa1!" + "x".repeat(124))).isTrue();
        assertThatCode(() -> PasswordPolicy.validate("SenhaForte!2026")).doesNotThrowAnyException();
    }

    @Test
    void rejeitaSenhaNulaCurtaOuLongaDemais() {
        assertThat(PasswordPolicy.isValid(null)).isFalse();
        assertThat(PasswordPolicy.isValid("Ab1!xyz")).isFalse();
        assertThat(PasswordPolicy.isValid("Aa1!" + "x".repeat(125))).isFalse();
    }

    @Test
    void rejeitaSenhaSemCadaClasseDeCaractere() {
        assertThat(PasswordPolicy.isValid("senhaforte!2026")).isFalse();
        assertThat(PasswordPolicy.isValid("SENHAFORTE!2026")).isFalse();
        assertThat(PasswordPolicy.isValid("SenhaForte!!")).isFalse();
        // Espaço em branco não conta como caractere especial.
        assertThat(PasswordPolicy.isValid("Senha Forte 2026")).isFalse();
    }

    @Test
    void validateLancaRegraDeNegocioComMensagemUnica() {
        assertThatThrownBy(() -> PasswordPolicy.validate("fraca"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage(PasswordPolicy.MESSAGE);
    }
}
