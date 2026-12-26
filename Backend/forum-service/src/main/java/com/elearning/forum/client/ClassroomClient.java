package com.elearning.forum.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(
        name = "skillora-classroom-service",
        configuration = ClassroomFeignConfiguration.class
)
public interface ClassroomClient {

    @GetMapping("/api/v1/internal/enrollments/eligibility")
    EligibilityResponse checkEligibility(
            @RequestParam("classId") Long classId,
            @RequestParam("studentId") String studentId
    );
}