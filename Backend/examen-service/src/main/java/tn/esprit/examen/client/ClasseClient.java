package tn.esprit.examen.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "classe-service")
public interface ClasseClient {

    @GetMapping("/api/v1/internal/enrollments/active")
    boolean hasActiveEnrollment(@RequestParam("courseId") Long courseId,
                                @RequestParam("studentId") String studentId);
}
