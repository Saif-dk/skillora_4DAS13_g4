package tn.esprit.examen.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Client OpenFeign vers le microservice Cours.
 * name = nom du service dans Eureka (spring.application.name de course-service) :
 * aucune URL ni aucun port écrit en dur, c'est le LoadBalancer qui résout l'instance.
 */
@FeignClient(name = "skillora-course-service", configuration = CourseFeignConfiguration.class)
public interface CourseClient {

    // Internal call: the public Course endpoint requires a user JWT.
    @GetMapping("/api/v1/internal/courses/{id}")
    CourseDto findById(@PathVariable("id") Long id);
}