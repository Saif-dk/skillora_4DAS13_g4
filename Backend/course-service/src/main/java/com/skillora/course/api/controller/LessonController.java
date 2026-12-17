package com.skillora.course.api.controller;

import com.skillora.course.api.dto.LessonCreateRequest;
import com.skillora.course.api.dto.LessonResponse;
import com.skillora.course.api.dto.LessonUpdateRequest;
import com.skillora.course.security.AuthenticatedUser;
import com.skillora.course.service.LessonService;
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

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Leçons", description = "Gestion des leçons d'un cours")
public class LessonController {

    private final LessonService lessonService;

    public LessonController(LessonService lessonService) {
        this.lessonService = lessonService;
    }

    @GetMapping("/courses/{courseId}/lessons")
    @Operation(summary = "Lister les leçons d'un cours")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des leçons retournée"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Cours introuvable")
    })
    public ResponseEntity<List<LessonResponse>> listLessons(
            @PathVariable("courseId") Long courseId,
            Authentication authentication
    ) {
        AuthenticatedUser user = currentUser(authentication);
        return ResponseEntity.ok(lessonService.listLessons(courseId, user.userId(), user.role()));
    }

    @PostMapping("/courses/{courseId}/lessons")
    @Operation(
            summary = "Ajouter une leçon à un cours",
            description = "Nécessite un token ADMIN (ou TEACHER propriétaire)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Leçon ajoutée"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Cours introuvable")
    })
    public ResponseEntity<LessonResponse> addLesson(
            @PathVariable("courseId") Long courseId,
            @Valid @RequestBody LessonCreateRequest request,
            Authentication authentication
    ) {
        AuthenticatedUser user = currentUser(authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(lessonService.addLesson(courseId, request, user.userId(), user.role()));
    }

    @PutMapping("/lessons/{lessonId}")
    @Operation(
            summary = "Modifier une leçon",
            description = "Nécessite un token ADMIN (ou TEACHER propriétaire)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Leçon mise à jour"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Leçon introuvable")
    })
    public ResponseEntity<LessonResponse> updateLesson(
            @PathVariable("lessonId") Long lessonId,
            @Valid @RequestBody LessonUpdateRequest request,
            Authentication authentication
    ) {
        AuthenticatedUser user = currentUser(authentication);
        return ResponseEntity.ok(lessonService.updateLesson(lessonId, request, user.userId(), user.role()));
    }

    @PatchMapping("/lessons/{lessonId}/reorder")
    @Operation(
            summary = "Réordonner une leçon",
            description = "Nécessite un token ADMIN (ou TEACHER propriétaire)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Position de la leçon mise à jour"),
            @ApiResponse(responseCode = "400", description = "Position invalide"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Leçon introuvable")
    })
    public ResponseEntity<LessonResponse> reorderLesson(
            @PathVariable("lessonId") Long lessonId,
            @RequestParam("position") Integer position,
            Authentication authentication
    ) {
        AuthenticatedUser user = currentUser(authentication);
        return ResponseEntity.ok(lessonService.reorderLesson(lessonId, position, user.userId(), user.role()));
    }

    @DeleteMapping("/lessons/{lessonId}")
    @Operation(
            summary = "Supprimer une leçon",
            description = "Nécessite un token ADMIN (ou TEACHER propriétaire)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Leçon supprimée"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Leçon introuvable")
    })
    public ResponseEntity<Void> deleteLesson(
            @PathVariable("lessonId") Long lessonId,
            Authentication authentication
    ) {
        AuthenticatedUser user = currentUser(authentication);
        lessonService.deleteLesson(lessonId, user.userId(), user.role());
        return ResponseEntity.noContent().build();
    }

    private AuthenticatedUser currentUser(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return user;
        }
        throw new AuthenticationCredentialsNotFoundException("Authentification requise");
    }
}


