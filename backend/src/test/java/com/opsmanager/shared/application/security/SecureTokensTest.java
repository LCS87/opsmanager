package com.opsmanager.shared.application.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Tokens opacos de 256 bits em Base64 URL-safe e hash SHA-256 em hexadecimal. */
class SecureTokensTest {

    @Test
    void generateProduzTokenUrlSafeDe256Bits() {
        String first = SecureTokens.generate();
        String second = SecureTokens.generate();

        assertThat(first).hasSize(43).matches("[A-Za-z0-9_-]{43}");
        assertThat(second).hasSize(43).isNotEqualTo(first);
    }

    @Test
    void sha256HexSegueVetoresConhecidos() {
        assertThat(SecureTokens.sha256Hex("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        assertThat(SecureTokens.sha256Hex(""))
                .isEqualTo("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
    }

    @Test
    void sha256HexDoTokenGeradoTem64CaracteresHexadecimaisDeterministicos() {
        String token = SecureTokens.generate();
        String hash = SecureTokens.sha256Hex(token);

        assertThat(hash).hasSize(64).matches("[0-9a-f]{64}");
        assertThat(SecureTokens.sha256Hex(token)).isEqualTo(hash);
        assertThat(SecureTokens.sha256Hex(token + "x")).isNotEqualTo(hash);
    }
}
