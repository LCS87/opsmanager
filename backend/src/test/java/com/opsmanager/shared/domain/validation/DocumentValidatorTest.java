package com.opsmanager.shared.domain.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Validação de CPF e CNPJ pelos dígitos verificadores. */
class DocumentValidatorTest {

    private static final String VALID_CPF = "52998224725";
    private static final String VALID_CNPJ = "11222333000181";

    @Test
    void normalizeRemoveNaoDigitosERetornaNullSemDigitos() {
        assertThat(DocumentValidator.normalize("529.982.247-25")).isEqualTo(VALID_CPF);
        assertThat(DocumentValidator.normalize("11.222.333/0001-81")).isEqualTo(VALID_CNPJ);
        assertThat(DocumentValidator.normalize(null)).isNull();
        assertThat(DocumentValidator.normalize("")).isNull();
        assertThat(DocumentValidator.normalize("abc-./")).isNull();
    }

    @Test
    void aceitaCpfECnpjValidosComOuSemMascara() {
        assertThat(DocumentValidator.isValid(VALID_CPF)).isTrue();
        assertThat(DocumentValidator.isValid("529.982.247-25")).isTrue();
        assertThat(DocumentValidator.isValid(VALID_CNPJ)).isTrue();
        assertThat(DocumentValidator.isValid("11.222.333/0001-81")).isTrue();
    }

    @Test
    void rejeitaCpfComPrimeiroOuSegundoDigitoInvalido() {
        // 529.982.247-15: primeiro dígito verificador errado.
        assertThat(DocumentValidator.isValid("52998224715")).isFalse();
        // 529.982.247-24: primeiro dígito correto, segundo errado.
        assertThat(DocumentValidator.isValid("52998224724")).isFalse();
    }

    @Test
    void rejeitaCnpjComPrimeiroOuSegundoDigitoInvalido() {
        // 11.222.333/0001-91: primeiro dígito verificador errado.
        assertThat(DocumentValidator.isValid("11222333000191")).isFalse();
        // 11.222.333/0001-80: primeiro dígito correto, segundo errado.
        assertThat(DocumentValidator.isValid("11222333000180")).isFalse();
    }

    @Test
    void rejeitaDocumentosComTodosOsDigitosIguais() {
        assertThat(DocumentValidator.isValid("11111111111")).isFalse();
        assertThat(DocumentValidator.isValid("00000000000000")).isFalse();
        assertThat(DocumentValidator.isValid("99999999999999")).isFalse();
    }

    @Test
    void rejeitaDocumentosNulosVaziosOuComTamanhoInvalido() {
        assertThat(DocumentValidator.isValid(null)).isFalse();
        assertThat(DocumentValidator.isValid("")).isFalse();
        assertThat(DocumentValidator.isValid("abc")).isFalse();
        assertThat(DocumentValidator.isValid("1234567890")).isFalse();
        assertThat(DocumentValidator.isValid("123456789012")).isFalse();
        assertThat(DocumentValidator.isValid("123456789012345")).isFalse();
    }

    @Test
    void aceitaCpfComDigitoVerificadorZero() {
        // 123.456.789-09 é um CPF válido com DV 0 e 9.
        assertThat(DocumentValidator.isValid("12345678909")).isTrue();
    }
}
