package tn.esprit.classe.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.classe.dto.EligibilityResponse;
import tn.esprit.classe.dto.PaymentCheckResponse;
import tn.esprit.classe.service.EnrollmentService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/internal")
@RequiredArgsConstructor
public class InternalController {

    private final EnrollmentService enrollmentService;

    @GetMapping("/enrollments/eligibility")
    EligibilityResponse eligibility(@RequestParam Long classId, @RequestParam String studentId) {
        return enrollmentService.eligibility(classId, studentId);
    }

    @GetMapping("/enrollments/{enrollmentId}/payment-check")
    PaymentCheckResponse paymentCheck(@PathVariable Long enrollmentId,
                                      @RequestParam String studentId,
                                      @RequestParam(required = false) String courseId) {
        return enrollmentService.paymentCheck(enrollmentId, studentId, courseId);
    }

    @GetMapping("/classes/{classId}/roster")
    List<String> roster(@PathVariable Long classId,
                         @RequestParam(defaultValue = "ACTIVE") String status,
                         @RequestParam(defaultValue = "0") int page,
                         @RequestParam(defaultValue = "100") int size) {
        return enrollmentService.roster(classId, status, page, size);
    }
}
