package com.nashtech.invoiceiq.unit;

import com.nashtech.invoiceiq.common.infrastructure.JwtKeyProvider;
import com.nashtech.invoiceiq.common.infrastructure.JwtProperties;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Duration;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtKeyProviderTests {

    @Test
    void generatesEphemeralKeysWhenConfiguredKeysAreMissingAndNotRequired() {
        JwtProperties properties = new JwtProperties(
                "https://api.invoiceiq.local",
                "invoiceiq-api",
                "dev-1",
                Duration.ofMinutes(15),
                Duration.ofDays(7),
                false,
                null,
                null
        );

        JwtKeyProvider provider = new JwtKeyProvider(properties);

        assertThat(provider.getPublicKey()).isNotNull();
        assertThat(provider.getPrivateKey()).isNotNull();
        assertThat(provider.getKeyId()).isEqualTo("dev-1");
    }

    @Test
    void throwsWhenConfiguredKeysAreRequiredButMissing() {
        JwtProperties properties = new JwtProperties(
                "https://api.invoiceiq.local",
                "invoiceiq-api",
                "prod-1",
                Duration.ofMinutes(15),
                Duration.ofDays(7),
                true,
                "",
                ""
        );

        assertThatThrownBy(() -> new JwtKeyProvider(properties))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("require-configured-keys=true");
    }

    @Test
    void parsesConfiguredPemKeysViaRsaKeyConverters() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair = generator.generateKeyPair();

        String publicPem = "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8)).encodeToString(keyPair.getPublic().getEncoded())
                + "\n-----END PUBLIC KEY-----";
        String privatePem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8)).encodeToString(keyPair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----";

        JwtProperties properties = new JwtProperties(
                "https://api.invoiceiq.local",
                "invoiceiq-api",
                "prod-1",
                Duration.ofMinutes(15),
                Duration.ofDays(7),
                true,
                publicPem,
                privatePem
        );

        JwtKeyProvider provider = new JwtKeyProvider(properties);

        assertThat(provider.getPublicKey()).isEqualTo(keyPair.getPublic());
        assertThat(provider.getPrivateKey()).isEqualTo(keyPair.getPrivate());
    }
}
