
package tn.esprit.skillora.payment.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final JwksKeyProvider jwksKeyProvider;
    private final String audience;

    public JwtService(
            JwksKeyProvider jwksKeyProvider,
            @Value("${app.jwt.audience:skillora-api}") String audience) {
        this.jwksKeyProvider = jwksKeyProvider;
        this.audience = audience;
    }

    public AuthUser parse(String token) {
        Jwt jwt = jwksKeyProvider.decode(token);

        if (jwt.getAudience() == null
                || !jwt.getAudience().contains(audience)) {
            throw new JwtException("Invalid JWT audience");
        }

        String tokenType = jwt.getClaimAsString("typ");

        if (!"user".equals(tokenType)) {
            throw new JwtException(
                    "Only user tokens are accepted on user endpoints"
            );
        }

        String userId = jwt.getSubject();
        String role = jwt.getClaimAsString("role");
        String email = jwt.getClaimAsString("email");
        String name = jwt.getClaimAsString("name");

        if (userId == null || userId.isBlank()
                || role == null || role.isBlank()
                || name == null || name.isBlank()) {
            throw new JwtException(
                    "JWT is missing required identity claims"
            );
        }

        return new AuthUser(userId, email, role, name);
    }
}
