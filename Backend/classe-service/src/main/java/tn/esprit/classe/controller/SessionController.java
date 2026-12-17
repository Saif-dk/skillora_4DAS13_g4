package tn.esprit.classe.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.classe.dto.SessionRequest;
import tn.esprit.classe.dto.SessionResponse;
import tn.esprit.classe.dto.SessionStatusRequest;
import tn.esprit.classe.service.ClassSessionService;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Séances", description = "Gestion des séances de classe")
public class SessionController {

    private final ClassSessionService classSessionService;

    @PostMapping("/classes/{classId}/sessions")
    @Operation(summary = "Créer une séance pour une classe")
    ResponseEntity<SessionResponse> create(@PathVariable Long classId,
                                           @Valid @RequestBody SessionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(classSessionService.create(classId, request));
    }

    @GetMapping("/classes/{classId}/sessions")
    @Operation(summary = "Lister les séances d'une classe")
    List<SessionResponse> list(@PathVariable Long classId) {
        return classSessionService.findByClassroom(classId);
    }

    @PutMapping("/sessions/{id}")
    @Operation(summary = "Modifier une séance")
    SessionResponse update(@PathVariable Long id, @Valid @RequestBody SessionRequest request) {
        return classSessionService.update(id, request);
    }

    @PatchMapping("/sessions/{id}/status")
    @Operation(summary = "Mettre à jour le statut d'une séance")
    SessionResponse updateStatus(@PathVariable Long id, @Valid @RequestBody SessionStatusRequest request) {
        return classSessionService.updateStatus(id, request);
    }

    @DeleteMapping("/sessions/{id}")
    @Operation(summary = "Supprimer une séance")
    ResponseEntity<Void> delete(@PathVariable Long id) {
        classSessionService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
