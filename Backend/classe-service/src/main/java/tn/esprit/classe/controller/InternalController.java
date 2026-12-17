package tn.esprit.classe.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.classe.dto.EligibilityResponse;
import tn.esprit.classe.service.EnrollmentService;

@RestController
@RequestMapping("/api/v1/internal/enrollments")
@RequiredArgsConstructor
@Tag(name = "Inscriptions (Interne)", description = "Endpoints internes d'éligibilité aux examens")
public class InternalController {

    private final EnrollmentService enrollmentService;

    @GetMapping("/eligibility")
    @Operation(summary = "Vérifier l'éligibilité d'un étudiant pour une classe")
    EligibilityResponse eligibility(@RequestParam Long classId, @RequestParam String studentId) {
        return enrollmentService.eligibility(classId, studentId);
    }

    @GetMapping("/active")
    @Operation(summary = "Vérifier si un étudiant a une inscription ACTIVE à une classe d'un cours")
    boolean activeForCourse(@RequestParam Long courseId, @RequestParam String studentId) {
        return enrollmentService.hasActiveEnrollmentInCourse(courseId, studentId);
    }
}
