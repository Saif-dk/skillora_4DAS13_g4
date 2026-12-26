
package com.elearning.user.security;

import com.elearning.user.model.Role;
import com.elearning.user.model.User;
import com.elearning.user.model.UserStatus;
import com.elearning.user.repository.RoleRepository;
import com.elearning.user.repository.UserRepository;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class KeycloakAuthenticationConverter
        implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public KeycloakAuthenticationConverter(
            UserRepository userRepository,
            RoleRepository roleRepository
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        String keycloakId = jwt.getSubject();

        if (keycloakId == null || keycloakId.isBlank()) {
            throw new IllegalArgumentException(
                    "Keycloak token has no subject"
            );
        }

        User user = userRepository.findByKeycloakId(keycloakId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No application profile linked to Keycloak account"
                ));

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "User account is not active"
            );
        }

        Role role = roleRepository.findById(user.getRoleId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "User role not found"
                ));

        return new UsernamePasswordAuthenticationToken(
                user.getId(),
                jwt,
                List.of(new SimpleGrantedAuthority(
                        "ROLE_" + role.getName()
                ))
        );
    }
}
