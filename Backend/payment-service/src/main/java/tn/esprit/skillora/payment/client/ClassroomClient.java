package tn.esprit.skillora.payment.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "skillora-classroom-service", configuration = ClassroomFeignConfiguration.class)
public interface ClassroomClient {

    @GetMapping("/api/v1/internal/enrollments/{enrollmentId}/payment-check")
    PaymentCheckResponse checkEnrollmentForPayment(
            @PathVariable("enrollmentId") String enrollmentId,
            @RequestParam("studentId") String studentId,
            @RequestParam("courseId") String courseId);
}
