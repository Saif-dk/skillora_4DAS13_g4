package tn.esprit.skillora.payment.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final ServiceTokenVerifier serviceTokenVerifier;

    public JwtAuthFilter(JwtService jwtService, ServiceTokenVerifier serviceTokenVerifier) {
        this.jwtService = jwtService;
        this.serviceTokenVerifier = serviceTokenVerifier;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")) {
            try {
                String token = authorization.substring(7);
                UsernamePasswordAuthenticationToken authentication;
                if (request.getRequestURI().startsWith("/api/v1/internal/")) {
                    ServiceIdentity service = serviceTokenVerifier.verify(token);
                    authentication = new UsernamePasswordAuthenticationToken(
                            service, null, List.of(new SimpleGrantedAuthority("ROLE_INTERNAL")));
                } else {
                    AuthUser user = jwtService.parse(token);
                    String role = user.role().toUpperCase(Locale.ROOT);
                    authentication = new UsernamePasswordAuthenticationToken(
                            user, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
                }
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (JwtException | IllegalArgumentException | IllegalStateException e) {
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }
}
