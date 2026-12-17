package tn.esprit.examen.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.examen.dto.QuestionRequest;
import tn.esprit.examen.model.Question;
import tn.esprit.examen.service.QuestionService;

@RestController
@RequestMapping("/api/questions")
@RequiredArgsConstructor
@Tag(name = "Questions", description = "Gestion unitaire des questions d'examen")
public class QuestionController {

    private final QuestionService questionService;

    @GetMapping("/{id}")
    @Operation(summary = "Obtenir une question par ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Question trouvée"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Compte désactivé"),
            @ApiResponse(responseCode = "404", description = "Question introuvable")
    })
    public Question detail(@PathVariable String id) {
        return questionService.findById(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier une question (TEACHER ou ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Question modifiée"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant ou compte désactivé"),
            @ApiResponse(responseCode = "404", description = "Question introuvable")
    })
    public Question modifier(@PathVariable String id, @Valid @RequestBody QuestionRequest r) {
        return questionService.modifierQuestion(id, r);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer une question (TEACHER ou ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Question supprimée"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant ou compte désactivé"),
            @ApiResponse(responseCode = "404", description = "Question introuvable")
    })
    public ResponseEntity<Void> supprimer(@PathVariable String id) {
        questionService.supprimerQuestion(id);
        return ResponseEntity.noContent().build();
    }
}
