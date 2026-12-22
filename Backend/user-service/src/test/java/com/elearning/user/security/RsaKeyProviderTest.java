package com.elearning.user.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class RsaKeyProviderTest {

    @TempDir
    Path tempDir;

    @Test
    void devKeyPairPersistsAcrossRestarts() {
        RsaKeyProvider first = new RsaKeyProvider("skillora-key-1", "", "", tempDir.toString());
        RsaKeyProvider second = new RsaKeyProvider("skillora-key-1", "", "", tempDir.toString());

        assertThat(second.getPublicKey().getModulus()).isEqualTo(first.getPublicKey().getModulus());
        assertThat(second.getPrivateKey().getModulus()).isEqualTo(first.getPrivateKey().getModulus());

        JwtService issuer = new JwtService(first, 60_000L, "skillora-user-service", "skillora-api");
        JwtService verifier = new JwtService(second, 60_000L, "skillora-user-service", "skillora-api");

        String token = issuer.generateToken("user-123", "prof@skillora.tn", "TEACHER");
        assertThat(verifier.parseUserToken(token).getSubject()).isEqualTo("user-123");
    }

    @Test
    void blankDevDirGeneratesEphemeralKeyPair() {
        RsaKeyProvider first = new RsaKeyProvider("skillora-key-1", "", "");
        RsaKeyProvider second = new RsaKeyProvider("skillora-key-1", "", "");

        assertThat(second.getPublicKey().getModulus()).isNotEqualTo(first.getPublicKey().getModulus());
    }
}
