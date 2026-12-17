package tn.esprit.classe.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.classe.dto.ClassroomRequest;
import tn.esprit.classe.dto.ClassroomResponse;
import tn.esprit.classe.exception.ForbiddenOperationException;
import tn.esprit.classe.security.AuthUser;
import tn.esprit.classe.service.ClassroomService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/classes")
@RequiredArgsConstructor
@Tag(name = "Classes", description = "Gestion des classes")
public class ClassroomController {

    private final ClassroomService classroomService;

    @PostMapping
    @Operation(summary = "Créer une classe (TEACHER ou ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Classe créée"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Compte désactivé ou rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Cours ou utilisateur introuvable"),
            @ApiResponse(responseCode = "409", description = "Le cours n'est pas publié"),
            @ApiResponse(responseCode = "503", description = "Service cours ou utilisateur temporairement indisponible")
    })
    ResponseEntity<ClassroomResponse> create(
            @Valid @RequestBody ClassroomRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        if (authUser != null) {
            if (!"ADMIN".equalsIgnoreCase(authUser.role())) {
                if (StringUtils.hasText(request.getInstructorId())
                        && !request.getInstructorId().equals(authUser.userId())) {
                    throw new ForbiddenOperationException("Un enseignant ne peut créer une classe que pour lui-même");
                }
                request.setInstructorId(authUser.userId());
            } else if (!StringUtils.hasText(request.getInstructorId())) {
                request.setInstructorId(authUser.userId());
            }
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(classroomService.create(request));
    }

    @GetMapping
    @Operation(summary = "Lister les classes (filtres optionnels courseId et instructorId)")
    List<ClassroomResponse> list(@RequestParam(required = false) Long courseId,
                                 @RequestParam(required = false) String instructorId) {
        return classroomService.findAll(courseId, instructorId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtenir le détail d'une classe par ID")
    ClassroomResponse detail(@PathVariable Long id) {
        return classroomService.findById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier une classe (TEACHER ou ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Classe modifiée"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Compte désactivé ou rôle insuffisant"),
            @ApiResponse(responseCode = "404", description = "Classe ou cours introuvable"),
            @ApiResponse(responseCode = "409", description = "Le cours n'est pas publié ou capacité insuffisante"),
            @ApiResponse(responseCode = "503", description = "Service cours temporairement indisponible")
    })
    ClassroomResponse update(
            @PathVariable Long id,
            @Valid @RequestBody ClassroomRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        if (authUser != null) {
            if (!"ADMIN".equalsIgnoreCase(authUser.role())) {
                if (StringUtils.hasText(request.getInstructorId())
                        && !request.getInstructorId().equals(authUser.userId())) {
                    throw new ForbiddenOperationException("Un enseignant ne peut modifier une classe que pour lui-même");
                }
                request.setInstructorId(authUser.userId());
            } else if (!StringUtils.hasText(request.getInstructorId())) {
                request.setInstructorId(authUser.userId());
            }
        }
        return classroomService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer une classe (TEACHER ou ADMIN)")
    ResponseEntity<Void> delete(@PathVariable Long id) {
        classroomService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
