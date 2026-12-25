
package tn.esprit.skillora.payment.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

@Component
public class JwksKeyProvider {

    private final String jwksUri;
    private final String issuer;

    private volatile JwtDecoder decoder;

    public JwksKeyProvider(
            @Value("${app.jwt.jwks-uri}") String jwksUri,
            @Value("${app.jwt.issuer:skillora-user-service}") String issuer) {
        this.jwksUri = jwksUri;
        this.issuer = issuer;
    }

    public Jwt decode(String token) {
        return decoder().decode(token);
    }

    private JwtDecoder decoder() {
        JwtDecoder current = decoder;

        if (current != null) {
            return current;
        }

        synchronized (this) {
            if (decoder == null) {
                if (jwksUri == null || jwksUri.isBlank()) {
                    throw new IllegalStateException(
                            "USER_SERVICE_JWKS_URI is not configured"
                    );
                }

                NimbusJwtDecoder nimbus = NimbusJwtDecoder
                        .withJwkSetUri(jwksUri)
                        .jwsAlgorithm(SignatureAlgorithm.RS256)
                        .build();

                nimbus.setJwtValidator(
                        JwtValidators.createDefaultWithIssuer(issuer)
                );

                decoder = nimbus;
            }

            return decoder;
        }
    }
}
