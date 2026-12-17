package com.skillora.course.api.controller;

import com.skillora.course.api.dto.CourseCreateRequest;
import com.skillora.course.api.dto.CourseResponse;
import com.skillora.course.api.dto.CourseSummaryResponse;
import com.skillora.course.api.dto.CourseUpdateRequest;
import com.skillora.course.api.dto.PageResponse;
import com.skillora.course.domain.enumeration.CourseStatus;
import com.skillora.course.security.AuthenticatedUser;
import com.skillora.course.service.CourseFilter;
import com.skillora.course.service.CourseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/courses")
@Tag(name = "Cours", description = "Gestion des cours")
public class CourseController {

    private final CourseService courseService;

    public CourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @PostMapping
    @Operation(
            summary = "Créer un cours",
            description = "Nécessite un token ADMIN (ou TEACHER)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cours créé avec succès"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant")
    })
    public ResponseEntity<CourseResponse> createCourse(
            @Valid @RequestBody CourseCreateRequest request,
            Authentication authentication
    ) {
        AuthenticatedUser user = currentUser(authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(courseService.createCourse(request, user.userId()));
    }

    @GetMapping
    @Operation(summary = "Lister les cours avec filtres et pagination")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des cours retournée"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant")
    })
    public ResponseEntity<PageResponse<CourseSummaryResponse>> listCourses(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) CourseStatus status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            Authentication authentication
    ) {
        AuthenticatedUser user = currentUser(authentication);
        CourseFilter filter = CourseFilter.of(search, status, page, size);
        return ResponseEntity.ok(courseService.listCourses(filter, user.userId(), user.role()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtenir le détail d'un cours par ID")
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
        AuthenticatedUser user = currentUser(authentication);
        return ResponseEntity.ok(courseService.getCourseById(id, user.userId(), user.role()));
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Modifier un cours",
            description = "Nécessite un token ADMIN (ou TEACHER propriétaire)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cours mis à jour"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Cours introuvable")
    })
    public ResponseEntity<CourseResponse> updateCourse(
            @PathVariable("id") Long id,
            @Valid @RequestBody CourseUpdateRequest request,
            Authentication authentication
    ) {
        AuthenticatedUser user = currentUser(authentication);
        return ResponseEntity.ok(courseService.updateCourse(id, request, user.userId(), user.role()));
    }

    @PatchMapping("/{id}/publish")
    @Operation(
            summary = "Publier un cours",
            description = "Nécessite un token ADMIN (ou TEACHER propriétaire)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cours publié"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Cours introuvable"),
            @ApiResponse(responseCode = "409", description = "Transition de statut impossible")
    })
    public ResponseEntity<CourseResponse> publishCourse(
            @PathVariable("id") Long id,
            Authentication authentication
    ) {
        AuthenticatedUser user = currentUser(authentication);
        return ResponseEntity.ok(courseService.publishCourse(id, user.userId(), user.role()));
    }

    @PatchMapping("/{id}/unpublish")
    @Operation(
            summary = "Dépublier un cours",
            description = "Nécessite un token ADMIN (ou TEACHER propriétaire)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cours dépublié"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Cours introuvable"),
            @ApiResponse(responseCode = "409", description = "Transition de statut impossible")
    })
    public ResponseEntity<CourseResponse> unpublishCourse(
            @PathVariable("id") Long id,
            Authentication authentication
    ) {
        AuthenticatedUser user = currentUser(authentication);
        return ResponseEntity.ok(courseService.unpublishCourse(id, user.userId(), user.role()));
    }

    @DeleteMapping("/{id}")
    @Operation(
            summary = "Supprimer un cours",
            description = "Nécessite un token ADMIN (ou TEACHER propriétaire)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Cours supprimé"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Cours introuvable")
    })
    public ResponseEntity<Void> deleteCourse(
            @PathVariable("id") Long id,
            Authentication authentication
    ) {
        AuthenticatedUser user = currentUser(authentication);
        courseService.deleteCourse(id, user.userId(), user.role());
        return ResponseEntity.noContent().build();
    }

    private AuthenticatedUser currentUser(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return user;
        }
        throw new AuthenticationCredentialsNotFoundException("Authentification requise");
    }
}
