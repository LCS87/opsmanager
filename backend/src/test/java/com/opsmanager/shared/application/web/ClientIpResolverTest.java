package com.opsmanager.shared.application.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Extração do IP do cliente para rate limit e auditoria. */
class ClientIpResolverTest {

    @Test
    void usaPrimeiroIpDoForwardedFor() {
        assertThat(
                        ClientIpResolver.resolve(
                                "203.0.113.10, 70.41.3.18, 150.172.238.178", "127.0.0.1"))
                .isEqualTo("203.0.113.10");
        assertThat(ClientIpResolver.resolve("  198.51.100.7  ", "127.0.0.1"))
                .isEqualTo("198.51.100.7");
    }

    @Test
    void usaRemoteAddressQuandoForwardedForAusenteOuEmBranco() {
        assertThat(ClientIpResolver.resolve(null, "192.0.2.55")).isEqualTo("192.0.2.55");
        assertThat(ClientIpResolver.resolve("   ", "192.0.2.55")).isEqualTo("192.0.2.55");
    }

    @Test
    void usaRemoteAddressQuandoPrimeiroValorDoForwardedForEhVazio() {
        assertThat(ClientIpResolver.resolve(", 203.0.113.9", "192.0.2.55")).isEqualTo("192.0.2.55");
        assertThat(ClientIpResolver.resolve(",", "192.0.2.55")).isEqualTo("192.0.2.55");
    }

    @Test
    void retornaUnknownSemForwardedForERemoteAddress() {
        assertThat(ClientIpResolver.resolve(null, null)).isEqualTo(ClientIpResolver.UNKNOWN);
        assertThat(ClientIpResolver.resolve("", "  ")).isEqualTo(ClientIpResolver.UNKNOWN);
    }

    @Test
    void truncaIpParaNoMaximo45Caracteres() {
        String longForwarded = "2001:0db8:85a3:0000:0000:8a2e:0370:7334:extra:longo";
        assertThat(ClientIpResolver.resolve(longForwarded, "127.0.0.1")).hasSize(45);

        String longRemote = "r".repeat(60);
        assertThat(ClientIpResolver.resolve(null, longRemote))
                .hasSize(45)
                .isEqualTo("r".repeat(45));
    }
}
