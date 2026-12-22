package tn.esprit.classe.service;

import tn.esprit.classe.dto.EligibilityResponse;
import tn.esprit.classe.dto.EnrollmentRequest;
import tn.esprit.classe.dto.EnrollmentResponse;
import tn.esprit.classe.dto.PaymentCheckResponse;

import java.util.List;

public interface EnrollmentService {

    EnrollmentResponse enroll(Long classroomId, EnrollmentRequest request);

    List<EnrollmentResponse> findByClassroom(Long classroomId);

    List<EnrollmentResponse> findByStudent(String studentId);

    void cancel(Long enrollmentId);

    EligibilityResponse eligibility(Long classroomId, String studentId);

    PaymentCheckResponse paymentCheck(Long enrollmentId, String studentId, String courseId);

    List<String> roster(Long classId, String status, int page, int size);
}
