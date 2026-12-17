package com.skillora.course.api.controller.internal;

import com.skillora.course.api.dto.CourseResponse;
import com.skillora.course.security.AuthenticatedUser;
import com.skillora.course.service.CourseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/internal")
@Tag(name = "Cours (Interne)", description = "Endpoints internes de consultation de cours")
public class CourseInternalController {

    private final CourseService courseService;

    public CourseInternalController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping("/courses/{id}")
    @Operation(summary = "Obtenir un cours par ID (interne)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cours trouvé"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Cours introuvable")
    })
    public ResponseEntity<CourseResponse> getCourseById(
            @PathVariable("id") Long id,
            Authentication authentication
    ) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new AuthenticationCredentialsNotFoundException("Authentification requise");
        }
        return ResponseEntity.ok(courseService.getCourseById(id, user.userId(), user.role()));
    }
}
