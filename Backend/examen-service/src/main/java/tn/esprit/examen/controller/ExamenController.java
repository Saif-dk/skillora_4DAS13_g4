package tn.esprit.examen.controller;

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
import org.springframework.web.bind.annotation.*;
import tn.esprit.examen.dto.ExamenRequest;
import tn.esprit.examen.dto.QuestionRequest;
import tn.esprit.examen.model.Examen;
import tn.esprit.examen.model.Question;
import tn.esprit.examen.security.AuthUser;
import tn.esprit.examen.service.ExamenService;
import tn.esprit.examen.service.QuestionService;

import java.util.List;

@RestController
@RequestMapping("/api/examens")
@RequiredArgsConstructor
@Tag(name = "Examens", description = "Gestion des examens et de leurs questions")
public class ExamenController {

    private final ExamenService examenService;
    private final QuestionService questionService;

    @PostMapping
    @Operation(summary = "Créer un examen (TEACHER ou ADMIN, teacherId extrait du token)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Examen créé"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant ou compte désactivé"),
            @ApiResponse(responseCode = "404", description = "Cours introuvable"),
            @ApiResponse(responseCode = "503", description = "Service cours temporairement indisponible")
    })
    public ResponseEntity<Examen> creer(@Valid @RequestBody ExamenRequest r,
                                        @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        if (authUser != null) {
            r.setTeacherId(authUser.userId());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(examenService.creerExamen(r));
    }

    @GetMapping
    @Operation(summary = "Lister les examens (filtre optionnel par courseId)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des examens"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Compte désactivé")
    })
    public List<Examen> liste(@RequestParam(required = false) String courseId) {
        return courseId == null ? examenService.findAll() : examenService.findByCourse(courseId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtenir le détail d'un examen par ID (inscription ACTIVE requise pour STUDENT)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Examen trouvé"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Inscription inactive/absente ou compte désactivé"),
            @ApiResponse(responseCode = "404", description = "Examen introuvable"),
            @ApiResponse(responseCode = "503", description = "Service classe temporairement indisponible")
    })
    public Examen detail(@PathVariable String id,
                         @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        if (authUser != null && "STUDENT".equalsIgnoreCase(authUser.role())) {
            examenService.verifyStudentAccess(id, authUser.userId());
        }
        return examenService.findById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un examen (TEACHER ou ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Examen modifié"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant ou compte désactivé"),
            @ApiResponse(responseCode = "404", description = "Examen ou cours introuvable"),
            @ApiResponse(responseCode = "503", description = "Service cours temporairement indisponible")
    })
    public Examen modifier(@PathVariable String id,
                           @Valid @RequestBody ExamenRequest r,
                           @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        if (authUser != null) {
            r.setTeacherId(authUser.userId());
        }
        return examenService.modifierExamen(id, r);
    }

    @PatchMapping("/{id}/publier")
    @Operation(summary = "Publier un examen (TEACHER ou ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Examen publié"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant ou compte désactivé"),
            @ApiResponse(responseCode = "404", description = "Examen introuvable")
    })
    public Examen publier(@PathVariable String id) {
        return examenService.publierExamen(id);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer un examen (TEACHER ou ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Examen supprimé"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant ou compte désactivé"),
            @ApiResponse(responseCode = "404", description = "Examen introuvable")
    })
    public ResponseEntity<Void> supprimer(@PathVariable String id) {
        examenService.supprimerExamen(id);
        return ResponseEntity.noContent().build();
    }

    // ---- Questions d'un examen ----
    @PostMapping("/{id}/questions")
    @Operation(summary = "Ajouter une question à un examen (TEACHER ou ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Question ajoutée"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant ou compte désactivé")
    })
    public ResponseEntity<Question> ajouterQuestion(@PathVariable String id,
                                                    @Valid @RequestBody QuestionRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED).body(questionService.ajouterQuestion(id, r));
    }

    @GetMapping("/{id}/questions")
    @Operation(summary = "Lister les questions d'un examen (inscription ACTIVE requise pour STUDENT)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des questions"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Inscription inactive/absente ou compte désactivé"),
            @ApiResponse(responseCode = "404", description = "Examen introuvable"),
            @ApiResponse(responseCode = "503", description = "Service classe temporairement indisponible")
    })
    public List<Question> questions(@PathVariable String id,
                                    @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        if (authUser != null && "STUDENT".equalsIgnoreCase(authUser.role())) {
            examenService.verifyStudentAccess(id, authUser.userId());
        }
        return questionService.findByExamen(id);
    }
}
