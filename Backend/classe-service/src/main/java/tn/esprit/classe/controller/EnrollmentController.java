package tn.esprit.classe.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.classe.dto.EnrollmentRequest;
import tn.esprit.classe.dto.EnrollmentResponse;
import tn.esprit.classe.security.AuthUser;
import tn.esprit.classe.service.EnrollmentService;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Inscriptions", description = "Gestion des inscriptions aux classes")
public class EnrollmentController {

    private final EnrollmentService enrollmentService;

    @PostMapping("/classes/{classId}/enrollments")
    @Operation(summary = "Inscrire un étudiant à une classe (STUDENT, studentId extrait du token)")
    ResponseEntity<EnrollmentResponse> enroll(
            @PathVariable Long classId,
            @RequestBody(required = false) EnrollmentRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        EnrollmentRequest effective = request != null ? request : new EnrollmentRequest();
        if (authUser != null) {
            effective.setStudentId(authUser.userId());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(enrollmentService.enroll(classId, effective));
    }

    @GetMapping("/classes/{classId}/enrollments")
    @Operation(summary = "Lister les inscriptions d'une classe")
    List<EnrollmentResponse> byClass(@PathVariable Long classId) {
        return enrollmentService.findByClassroom(classId);
    }

    @GetMapping("/enrollments")
    @Operation(summary = "Lister les inscriptions d'un étudiant")
    List<EnrollmentResponse> byStudent(
            @RequestParam(required = false) String studentId,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        String targetStudentId = StringUtils.hasText(studentId)
                ? studentId
                : (authUser != null ? authUser.userId() : null);
        return enrollmentService.findByStudent(targetStudentId);
    }

    @DeleteMapping("/enrollments/{id}")
    @Operation(summary = "Annuler une inscription")
    ResponseEntity<Void> cancel(@PathVariable Long id) {
        enrollmentService.cancel(id);
        return ResponseEntity.noContent().build();
    }
}
