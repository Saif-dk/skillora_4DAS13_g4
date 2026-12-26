
package com.elearning.user.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SkilloraAuthenticationConverter
        implements Converter<Jwt, AbstractAuthenticationToken> {

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        String userId = jwt.getSubject();
        String role = jwt.getClaimAsString("role");
        String type = jwt.getClaimAsString("typ");

        if (userId == null || userId.isBlank()
                || role == null || role.isBlank()
                || !"user".equals(type)) {
            throw new IllegalArgumentException("Invalid Skillora user token");
        }

        return new UsernamePasswordAuthenticationToken(
                userId,
                jwt,
                List.of(new SimpleGrantedAuthority("ROLE_" + role))
        );
    }
}
