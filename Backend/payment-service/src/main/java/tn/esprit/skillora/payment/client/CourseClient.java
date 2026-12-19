package tn.esprit.skillora.payment.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "skillora-course-service", configuration = RetryingGetFeignConfiguration.class)
public interface CourseClient {

    @GetMapping("/api/v1/courses/{id}")
    CourseInfo getCourse(@PathVariable("id") String id);
}
