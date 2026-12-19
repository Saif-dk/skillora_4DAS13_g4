package tn.esprit.skillora.payment.service;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.stereotype.Service;
import tn.esprit.skillora.payment.client.CourseClient;
import tn.esprit.skillora.payment.client.CourseInfo;
import tn.esprit.skillora.payment.exception.DependencyUnavailableException;
import tn.esprit.skillora.payment.exception.BadRequestException;
import tn.esprit.skillora.payment.exception.ResourceNotFoundException;

@Service
public class CourseCommunicationService {

    private final CourseClient courseClient;

    public CourseCommunicationService(CourseClient courseClient) {
        this.courseClient = courseClient;
    }

    @CircuitBreaker(name = "course-service")
    public CourseInfo getCourse(String courseId) {
        try {
            return courseClient.getCourse(courseId);
        } catch (FeignException exception) {
            if (exception.status() == 404) {
                throw new ResourceNotFoundException("Course " + courseId + " not found");
            }
            if (exception.status() == 400 || exception.status() == 422) {
                throw new BadRequestException("Course ID is invalid");
            }
            throw new DependencyUnavailableException("Course service is unavailable", exception);
        }
    }
}
