package tn.esprit.skillora.payment.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ServiceTokenVerifier {

    private final String jwksUri;
    private final String issuer;
    private final String audience;
    private volatile JwtDecoder decoder;

    public ServiceTokenVerifier(
            @Value("${app.service-token.jwks-uri:}") String jwksUri,
            @Value("${app.service-token.issuer:skillora-user-service}") String issuer,
            @Value("${app.service-token.audience:skillora-payment-service}") String audience) {
        this.jwksUri = jwksUri;
        this.issuer = issuer;
        this.audience = audience;
    }

    public ServiceIdentity verify(String token) {
        Jwt jwt = decoder().decode(token);
        if (!jwt.getAudience().contains(audience)) {
            throw new JwtException("Service token audience is invalid");
        }
        String scope = jwt.getClaimAsString("scope");
        if (scope == null || !List.of(scope.split("\\s+")).contains("internal")) {
            throw new JwtException("Service token does not have the internal scope");
        }
        String serviceId = jwt.getSubject();
        if (serviceId == null || serviceId.isBlank()) {
            throw new JwtException("Service token has no subject");
        }
        return new ServiceIdentity(serviceId);
    }

    private JwtDecoder decoder() {
        JwtDecoder current = decoder;
        if (current != null) {
            return current;
        }
        synchronized (this) {
            if (decoder == null) {
                if (jwksUri.isBlank()) {
                    throw new IllegalStateException("SERVICE_TOKEN_JWKS_URI is not configured");
                }
                NimbusJwtDecoder nimbus = NimbusJwtDecoder.withJwkSetUri(jwksUri).build();
                OAuth2TokenValidator<Jwt> issuerValidator = JwtValidators.createDefaultWithIssuer(issuer);
                nimbus.setJwtValidator(new DelegatingOAuth2TokenValidator<>(issuerValidator));
                decoder = nimbus;
            }
            return decoder;
        }
    }
}
