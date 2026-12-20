package com.elearning.user.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

@Component
public class RsaKeyProvider {

    private static final Logger log = LoggerFactory.getLogger(RsaKeyProvider.class);
    private static final String PROP_PRIVATE_KEY = "privateKey";
    private static final String PROP_PUBLIC_KEY = "publicKey";

    private final String keyId;
    private final RSAPrivateKey privateKey;
    private final RSAPublicKey publicKey;

    public RsaKeyProvider(String keyId, String privateKeyPem, String publicKeyPem) {
        this(keyId, privateKeyPem, publicKeyPem, "");
    }

    @Autowired
    public RsaKeyProvider(
            @Value("${app.jwt.key-id:skillora-key-1}") String keyId,
            @Value("${app.jwt.private-key:}") String privateKeyPem,
            @Value("${app.jwt.public-key:}") String publicKeyPem,
            @Value("${app.jwt.dev-key-dir:}") String devKeyDir) {
        this.keyId = keyId;
        if (privateKeyPem != null && !privateKeyPem.isBlank()
                && publicKeyPem != null && !publicKeyPem.isBlank()) {
            this.privateKey = parsePrivateKey(privateKeyPem);
            this.publicKey = parsePublicKey(publicKeyPem);
            log.info("Loaded configured RSA keypair for JWT signing (kid={})", keyId);
        } else if (devKeyDir != null && !devKeyDir.isBlank()) {
            KeyPair kp = loadOrCreateDevKeyPair(devKeyDir, keyId);
            this.privateKey = (RSAPrivateKey) kp.getPrivate();
            this.publicKey = (RSAPublicKey) kp.getPublic();
        } else {
            KeyPair kp = generateKeyPair();
            this.privateKey = (RSAPrivateKey) kp.getPrivate();
            this.publicKey = (RSAPublicKey) kp.getPublic();
            log.warn("No JWT RSA keys configured (JWT_PRIVATE_KEY / JWT_PUBLIC_KEY). " +
                    "Generated ephemeral RSA-2048 keypair for development (kid={}). " +
                    "Configure persistent PEM keys in production.", keyId);
        }
    }

    private static KeyPair loadOrCreateDevKeyPair(String devKeyDir, String keyId) {
        String safeKid = keyId.replaceAll("[^a-zA-Z0-9._-]", "_");
        Path keyFile = Path.of(devKeyDir, "user-service-jwt-" + safeKid + ".properties");
        if (Files.isRegularFile(keyFile)) {
            try (InputStream in = Files.newInputStream(keyFile)) {
                Properties props = new Properties();
                props.load(in);
                String priv = props.getProperty(PROP_PRIVATE_KEY);
                String pub = props.getProperty(PROP_PUBLIC_KEY);
                if (priv != null && !priv.isBlank() && pub != null && !pub.isBlank()) {
                    KeyPair loaded = new KeyPair(parsePublicKey(pub), parsePrivateKey(priv));
                    log.info("Loaded persisted development RSA keypair (kid={}, file={})", keyId, keyFile);
                    return loaded;
                }
            } catch (Exception ex) {
                log.warn("Unable to read persisted dev RSA keypair at {}: {}. Regenerating.", keyFile, ex.getMessage());
            }
        }

        KeyPair kp = generateKeyPair();
        try {
            Files.createDirectories(keyFile.getParent());
            Properties props = new Properties();
            props.setProperty(PROP_PRIVATE_KEY, Base64.getEncoder().encodeToString(kp.getPrivate().getEncoded()));
            props.setProperty(PROP_PUBLIC_KEY, Base64.getEncoder().encodeToString(kp.getPublic().getEncoded()));
            try (OutputStream out = Files.newOutputStream(keyFile)) {
                props.store(out, "Skillora local development JWT RSA keypair (DO NOT COMMIT)");
            }
            try {
                Files.setPosixFilePermissions(keyFile, PosixFilePermissions.fromString("rw-------"));
            } catch (UnsupportedOperationException | IOException ignored) {
                // Non-POSIX filesystem (e.g. Windows)
            }
            log.warn("Generated and persisted development RSA-2048 keypair (kid={}, file={}). " +
                    "Configure JWT_PRIVATE_KEY / JWT_PUBLIC_KEY in production.", keyId, keyFile);
        } catch (IOException ex) {
            log.warn("Could not persist dev RSA keypair at {}: {}. Using ephemeral keypair.", keyFile, ex.getMessage());
        }
        return kp;
    }

    public String getKeyId() {
        return keyId;
    }

    public RSAPrivateKey getPrivateKey() {
        return privateKey;
    }

    public RSAPublicKey getPublicKey() {
        return publicKey;
    }

    public Map<String, Object> toJwkSet() {
        Map<String, Object> jwk = new LinkedHashMap<>();
        jwk.put("kty", "RSA");
        jwk.put("use", "sig");
        jwk.put("alg", "RS256");
        jwk.put("kid", keyId);
        jwk.put("n", base64UrlUnsigned(publicKey.getModulus()));
        jwk.put("e", base64UrlUnsigned(publicKey.getPublicExponent()));
        return Map.of("keys", List.of(jwk));
    }

    private static String base64UrlUnsigned(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            byte[] stripped = new byte[bytes.length - 1];
            System.arraycopy(bytes, 1, stripped, 0, stripped.length);
            bytes = stripped;
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to generate RSA keypair", ex);
        }
    }

    private static RSAPrivateKey parsePrivateKey(String pemOrBase64) {
        try {
            String normalized = stripPem(pemOrBase64, "PRIVATE KEY");
            byte[] decoded = Base64.getDecoder().decode(normalized);
            return (RSAPrivateKey) KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(decoded));
        } catch (Exception ex) {
            throw new IllegalStateException("Invalid RSA private key configuration (expected PKCS8 PEM/base64)", ex);
        }
    }

    private static RSAPublicKey parsePublicKey(String pemOrBase64) {
        try {
            String normalized = stripPem(pemOrBase64, "PUBLIC KEY");
            byte[] decoded = Base64.getDecoder().decode(normalized);
            return (RSAPublicKey) KeyFactory.getInstance("RSA")
                    .generatePublic(new X509EncodedKeySpec(decoded));
        } catch (Exception ex) {
            throw new IllegalStateException("Invalid RSA public key configuration (expected X509 PEM/base64)", ex);
        }
    }

    private static String stripPem(String input, String type) {
        return input
                .replace("\\n", "\n")
                .replace("-----BEGIN " + type + "-----", "")
                .replace("-----END " + type + "-----", "")
                .replaceAll("\\s+", "");
    }
}

