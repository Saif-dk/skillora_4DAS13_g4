package tn.esprit.skillora.payment.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "classe-service")
public interface ClasseClient {

    @GetMapping("/api/v1/internal/enrollments/eligibility")
    EligibilityDto checkEligibility(@RequestParam("classId") Long classId,
                                    @RequestParam("studentId") String studentId);
}
