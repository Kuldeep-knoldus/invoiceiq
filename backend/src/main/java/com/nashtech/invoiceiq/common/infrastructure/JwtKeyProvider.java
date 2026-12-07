package com.nashtech.invoiceiq.common.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;

@Component
public final class JwtKeyProvider {

    private static final Logger log = LoggerFactory.getLogger(JwtKeyProvider.class);

    private final RSAPublicKey publicKey;
    private final RSAPrivateKey privateKey;
    private final String keyId;

    public JwtKeyProvider(JwtProperties properties) {
        this.keyId = properties.keyId();
        boolean hasPublic = properties.publicKeyPem() != null && !properties.publicKeyPem().isBlank();
        boolean hasPrivate = properties.privateKeyPem() != null && !properties.privateKeyPem().isBlank();

        if (hasPublic && hasPrivate) {
            this.publicKey = RsaKeyConverters.x509().convert(toUtf8Stream(properties.publicKeyPem()));
            this.privateKey = RsaKeyConverters.pkcs8().convert(toUtf8Stream(properties.privateKeyPem()));
        } else {
            if (properties.requireConfiguredKeys()) {
                throw new IllegalStateException(
                        "JWT RSA keys must be configured when invoiceiq.security.jwt.require-configured-keys=true"
                );
            }
            log.warn("No JWT RSA keys configured; generating ephemeral RSA-2048 keypair for local/test use only");
            KeyPair generated = generateEphemeralRsaKeyPair();
            this.publicKey = (RSAPublicKey) generated.getPublic();
            this.privateKey = (RSAPrivateKey) generated.getPrivate();
        }
    }

    public RSAPublicKey getPublicKey() {
        return publicKey;
    }

    public RSAPrivateKey getPrivateKey() {
        return privateKey;
    }

    public String getKeyId() {
        return keyId;
    }

    private static KeyPair generateEphemeralRsaKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate ephemeral RSA keypair", ex);
        }
    }

    private static ByteArrayInputStream toUtf8Stream(String pem) {
        return new ByteArrayInputStream(pem.getBytes(StandardCharsets.UTF_8));
    }
}
