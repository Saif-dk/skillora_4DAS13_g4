package tn.esprit.skillora.payment.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "skillora-course-service")
public interface CourseClient {

    @GetMapping("/api/v1/courses/{id}")
    CourseDto getCourseById(@PathVariable("id") Long id);
}
