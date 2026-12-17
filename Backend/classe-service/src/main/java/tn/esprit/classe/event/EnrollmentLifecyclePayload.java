package tn.esprit.classe.event;

public record EnrollmentLifecyclePayload(
        Long enrollmentId,
        Long classId,
        Long courseId,
        String studentId
) {
}
