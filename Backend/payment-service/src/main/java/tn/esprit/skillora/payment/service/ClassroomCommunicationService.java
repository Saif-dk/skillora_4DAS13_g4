package tn.esprit.skillora.payment.service;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.stereotype.Service;
import tn.esprit.skillora.payment.client.ClassroomClient;
import tn.esprit.skillora.payment.client.PaymentCheckResponse;
import tn.esprit.skillora.payment.exception.ConflictException;
import tn.esprit.skillora.payment.exception.DependencyUnavailableException;
import tn.esprit.skillora.payment.exception.ResourceNotFoundException;
import tn.esprit.skillora.payment.exception.BadRequestException;

@Service
public class ClassroomCommunicationService {

    private final ClassroomClient classroomClient;

    public ClassroomCommunicationService(ClassroomClient classroomClient) {
        this.classroomClient = classroomClient;
    }

    @CircuitBreaker(name = "classroom-service")
    public PaymentCheckResponse checkEnrollment(String enrollmentId, String studentId, String courseId) {
        try {
            PaymentCheckResponse response =
                    classroomClient.checkEnrollmentForPayment(enrollmentId, studentId, courseId);
            if (response == null || !response.exists()) {
                throw new ResourceNotFoundException("Enrollment " + enrollmentId + " not found");
            }
            if (!response.ownedByStudent() || !"PENDING_PAYMENT".equals(response.status())
                    || !response.payable() || !courseId.equals(response.courseId())) {
                throw new ConflictException("Enrollment is not payable by this student for this course");
            }
            return response;
        } catch (FeignException exception) {
            if (exception.status() == 404) {
                throw new ResourceNotFoundException("Enrollment " + enrollmentId + " not found");
            }
            if (exception.status() == 400 || exception.status() == 422) {
                throw new BadRequestException("Enrollment payment details are invalid");
            }
            throw new DependencyUnavailableException("Classroom service is unavailable", exception);
        }
    }
}
