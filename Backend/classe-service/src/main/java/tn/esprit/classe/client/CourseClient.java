package tn.esprit.classe.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
        name = "skillora-course-service",
        configuration = CourseFeignConfiguration.class
)
public interface CourseClient {

    @GetMapping("/api/v1/internal/courses/{id}")
    CourseDto getCourseById(@PathVariable("id") String id);
}