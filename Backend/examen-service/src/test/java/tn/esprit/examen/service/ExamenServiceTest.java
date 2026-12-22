package tn.esprit.examen.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.examen.dto.ExamenRequest;
import tn.esprit.examen.event.ExamenEventPublisher;
import tn.esprit.examen.exception.ResourceNotFoundException;
import tn.esprit.examen.model.Examen;
import tn.esprit.examen.model.StatutExamen;
import tn.esprit.examen.repository.ExamenRepository;
import tn.esprit.examen.repository.QuestionRepository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExamenServiceTest {

    @Mock ExamenRepository examenRepository;
    @Mock QuestionRepository questionRepository;
    @Mock CourseCommunicationService courseCommunicationService;
    @Mock ExamenEventPublisher examenEventPublisher;

    private ExamenService service;

    @BeforeEach
    void setUp() {
        service = new ExamenService(
                examenRepository,
                questionRepository,
                courseCommunicationService,
                examenEventPublisher);
    }

    @Test
    void findAllUsesRepositoryOnly() {
        when(examenRepository.findAll()).thenReturn(Collections.emptyList());

        assertEquals(Collections.emptyList(), service.findAll());

        verify(examenRepository).findAll();
        verifyNoInteractions(courseCommunicationService);
    }

    @Test
    void findByCourseUsesLocalRepositoryOnly() {
        Examen exam = exam("exam-1", "course-1");
        when(examenRepository.findByCourseId("course-1")).thenReturn(List.of(exam));

        assertEquals(List.of(exam), service.findByCourse("course-1"));

        verify(examenRepository).findByCourseId("course-1");
        verifyNoInteractions(courseCommunicationService);
    }

    @Test
    void findByUnknownCourseReturnsEmptyListWithoutRemoteCall() {
        when(examenRepository.findByCourseId("missing-course")).thenReturn(Collections.emptyList());

        assertEquals(Collections.emptyList(), service.findByCourse("missing-course"));

        verify(examenRepository).findByCourseId("missing-course");
        verifyNoInteractions(courseCommunicationService);
    }

    @Test
    void findByIdReturnsLocalExamWithoutRemoteCall() {
        Examen exam = exam("exam-1", "course-1");
        when(examenRepository.findById("exam-1")).thenReturn(Optional.of(exam));

        assertEquals(exam, service.findById("exam-1"));

        verify(examenRepository).findById("exam-1");
        verifyNoInteractions(courseCommunicationService);
    }

    @Test
    void findByMissingIdThrowsAndNeverCallsCourse() {
        when(examenRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.findById("missing"));

        verify(examenRepository).findById("missing");
        verifyNoInteractions(courseCommunicationService);
    }

    @Test
    void createValidatesCourseBeforeSaving() {
        ExamenRequest request = request("course-1");
        Examen saved = exam("exam-1", "course-1");
        when(examenRepository.save(any(Examen.class))).thenReturn(saved);

        assertEquals(saved, service.creerExamen(request));

        verify(courseCommunicationService).verifierCours("course-1");
        verify(examenRepository).save(any(Examen.class));
    }

    @Test
    void updateValidatesCourseOnlyWhenCourseChanges() {
        Examen existing = exam("exam-1", "course-1");
        when(examenRepository.findById("exam-1")).thenReturn(Optional.of(existing));
        when(examenRepository.save(existing)).thenReturn(existing);

        service.modifierExamen("exam-1", request("course-2"));

        verify(courseCommunicationService).verifierCours("course-2");
        verify(examenRepository).save(existing);
    }

    @Test
    void updateDoesNotValidateCourseWhenCourseIsUnchanged() {
        Examen existing = exam("exam-1", "course-1");
        when(examenRepository.findById("exam-1")).thenReturn(Optional.of(existing));
        when(examenRepository.save(existing)).thenReturn(existing);

        service.modifierExamen("exam-1", request("course-1"));

        verify(courseCommunicationService, never()).verifierCours(anyString());
        verify(examenRepository).save(existing);
    }

    @Test
    void failedCreateValidationPreventsSave() {
        ExamenRequest request = request("missing-course");
        org.mockito.Mockito.doThrow(
                        new ResourceNotFoundException("Cours introuvable"))
                .when(courseCommunicationService).verifierCours("missing-course");

        assertThrows(ResourceNotFoundException.class,
                () -> service.creerExamen(request));

        verify(examenRepository, never()).save(any(Examen.class));
    }

    @Test
    void failedUpdateValidationPreventsSave() {
        Examen existing = exam("exam-1", "course-1");
        when(examenRepository.findById("exam-1")).thenReturn(Optional.of(existing));
        org.mockito.Mockito.doThrow(
                        new ResourceNotFoundException("Cours introuvable"))
                .when(courseCommunicationService).verifierCours("missing-course");

        assertThrows(ResourceNotFoundException.class,
                () -> service.modifierExamen("exam-1", request("missing-course")));

        verify(examenRepository, never()).save(any(Examen.class));
    }

    private ExamenRequest request(String courseId) {
        ExamenRequest request = new ExamenRequest();
        request.setTitre("Java Exam");
        request.setDescription("Description");
        request.setDateExamen(LocalDateTime.now().plusDays(1));
        request.setDuree(60);
        request.setCourseId(courseId);
        request.setTeacherId("teacher-1");
        return request;
    }

    private Examen exam(String id, String courseId) {
        return Examen.builder()
                .id(id)
                .titre("Java Exam")
                .description("Description")
                .dateExamen(LocalDateTime.now().plusDays(1))
                .duree(60)
                .courseId(courseId)
                .teacherId("teacher-1")
                .noteTotale(0)
                .statut(StatutExamen.BROUILLON)
                .build();
    }
}
