package com.elearning.user.controller;

import com.elearning.user.dto.AuthResponse;
import com.elearning.user.dto.LoginRequest;
import com.elearning.user.dto.RegisterRequest;
import com.elearning.user.dto.ServiceTokenRequest;
import com.elearning.user.dto.ServiceTokenResponse;
import com.elearning.user.dto.UserResponse;
import com.elearning.user.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentification", description = "Endpoints publics d'inscription et de connexion JWT")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @SecurityRequirements
    @Operation(
            summary = "Inscrire un nouvel utilisateur",
            description = "Crée un compte utilisateur actif avec le rôle STUDENT (par défaut) ou TEACHER. L'inscription en tant qu'ADMIN est interdite."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Utilisateur créé avec succès"),
            @ApiResponse(responseCode = "400", description = "Données invalides, mot de passe trop court ou rôle interdit"),
            @ApiResponse(responseCode = "409", description = "Adresse email déjà utilisée")
    })
    public ResponseEntity<UserResponse> register(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Informations du nouvel utilisateur",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "Inscription étudiant",
                                    value = """
                                            {
                                              "firstName": "Yassine",
                                              "lastName": "Ben Ali",
                                              "email": "etudiant1@test.com",
                                              "password": "Test1234!",
                                              "role": "STUDENT"
                                            }
                                            """
                            )
                    )
            )
            @Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(
            summary = "Authentifier un utilisateur et obtenir un token JWT",
            description = "Vérifie l'email et le mot de passe, puis vérifie que le compte est ACTIVE avant de délivrer un token JWT valide 24h."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Authentification réussie, token JWT retourné"),
            @ApiResponse(responseCode = "400", description = "Corps de la requête invalide ou champs manquants"),
            @ApiResponse(responseCode = "401", description = "Email ou mot de passe incorrect"),
            @ApiResponse(responseCode = "403", description = "Compte désactivé (statut INACTIVE)")
    })
    public ResponseEntity<AuthResponse> login(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Identifiants de connexion",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                    @ExampleObject(
                                            name = "Connexion étudiant",
                                            value = """
                                                    {
                                                      "email": "etudiant1@test.com",
                                                      "password": "Test1234!"
                                                    }
                                                    """
                                    ),
                                    @ExampleObject(
                                            name = "Connexion administrateur",
                                            value = """
                                                    {
                                                      "email": "admin@elearning.com",
                                                      "password": "Admin123!"
                                                    }
                                                    """
                                    )
                            }
                    )
            )
            @Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }
    @SecurityRequirement(name = "keycloakBearer")
    @PostMapping("/exchange")
    @Operation(
            summary = "Exchange Keycloak token for Skillora JWT",
            description = "Validates the Keycloak access token and returns a Skillora application JWT."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Token exchange successful"),
            @ApiResponse(responseCode = "401", description = "Invalid or missing Keycloak token"),
            @ApiResponse(responseCode = "403", description = "User account is inactive")
    })
    public ResponseEntity<AuthResponse> exchangeToken(
            Authentication authentication
    ) {
        String userId = (String) authentication.getPrincipal();

        return ResponseEntity.ok(
                authService.exchangeKeycloakToken(userId)
        );
    }
    @PostMapping("/service-token")
    @SecurityRequirements
    @Operation(
            summary = "Obtenir un Service Token RS256 interne",
            description = "Émet un JWT interne de courte durée (scope=internal, typ=service) destiné aux communications service-à-service."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Service Token émis"),
            @ApiResponse(responseCode = "400", description = "Requête invalide"),
            @ApiResponse(responseCode = "401", description = "Identifiants client invalides")
    })
    public ResponseEntity<ServiceTokenResponse> issueServiceToken(
            @Valid @RequestBody ServiceTokenRequest request) {
        return ResponseEntity.ok(authService.issueServiceToken(request));
    }
}
