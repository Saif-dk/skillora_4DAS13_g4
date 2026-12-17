package tn.esprit.examen.service;

import feign.FeignException;
import feign.Request;
import feign.RequestTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import tn.esprit.examen.client.ClasseClient;
import tn.esprit.examen.client.CourseClient;
import tn.esprit.examen.client.CourseDto;
import tn.esprit.examen.dto.ExamenRequest;
import tn.esprit.examen.exception.ForbiddenOperationException;
import tn.esprit.examen.exception.ResourceNotFoundException;
import tn.esprit.examen.exception.ServiceUnavailableException;
import tn.esprit.examen.model.Examen;
import tn.esprit.examen.model.StatutExamen;
import tn.esprit.examen.repository.ExamenRepository;
import tn.esprit.examen.repository.QuestionRepository;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExamenServiceTest {

    @Mock
    private ExamenRepository examenRepository;
    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private CourseClient courseClient;
    @Mock
    private ClasseClient classeClient;
    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    private ExamenService service;

    @BeforeEach
    void setUp() {
        service = new ExamenService(
                examenRepository, questionRepository, courseClient, classeClient, applicationEventPublisher);
        service.setCourseCheckEnabled(true);
        service.setClasseCheckEnabled(true);
    }

    @Test
    void creerExamenVerifiesCourseExistsAndSaves() {
        when(courseClient.getCourseById(10L)).thenReturn(new CourseDto(10L, "Java", "PUBLISHED"));
        when(examenRepository.save(any(Examen.class))).thenAnswer(inv -> {
            Examen ex = inv.getArgument(0);
            ex.setId("ex-1");
            return ex;
        });

        Examen saved = service.creerExamen(request("10", "teacher-1"));

        assertThat(saved.getId()).isEqualTo("ex-1");
        assertThat(saved.getTeacherId()).isEqualTo("teacher-1");
        assertThat(saved.getStatut()).isEqualTo(StatutExamen.BROUILLON);
    }

    @Test
    void creerExamenThrows404WhenCourseNotFound() {
        Request feignReq = Request.create(Request.HttpMethod.GET, "/api/v1/courses/999", Map.of(), null, StandardCharsets.UTF_8, new RequestTemplate());
        when(courseClient.getCourseById(999L))
                .thenThrow(new FeignException.NotFound("not found", feignReq, null, Map.of()));

        assertThatThrownBy(() -> service.creerExamen(request("999", "teacher-1")))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(examenRepository, never()).save(any());
    }

    @Test
    void creerExamenThrows503WhenCourseServiceUnavailable() {
        when(courseClient.getCourseById(10L)).thenThrow(new RuntimeException("timeout"));

        assertThatThrownBy(() -> service.creerExamen(request("10", "teacher-1")))
                .isInstanceOf(ServiceUnavailableException.class);
        verify(examenRepository, never()).save(any());
    }

    @Test
    void verifyStudentAccessAllowsActiveEnrollmentAndRejectsInactive() {
        Examen published = Examen.builder().id("ex-1").courseId("10").statut(StatutExamen.PUBLIE).build();
        when(examenRepository.findById("ex-1")).thenReturn(Optional.of(published));
        when(classeClient.hasActiveEnrollment(10L, "stu-1")).thenReturn(true);
        when(classeClient.hasActiveEnrollment(10L, "stu-2")).thenReturn(false);

        service.verifyStudentAccess("ex-1", "stu-1");

        assertThatThrownBy(() -> service.verifyStudentAccess("ex-1", "stu-2"))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void verifyStudentAccessRejectsDisabledExamen() {
        Examen disabled = Examen.builder().id("ex-2").courseId("10").statut(StatutExamen.DESACTIVE).build();
        when(examenRepository.findById("ex-2")).thenReturn(Optional.of(disabled));

        assertThatThrownBy(() -> service.verifyStudentAccess("ex-2", "stu-1"))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    private ExamenRequest request(String courseId, String teacherId) {
        ExamenRequest req = new ExamenRequest();
        req.setTitre("Examen Java");
        req.setDescription("Desc");
        req.setDateExamen(LocalDateTime.now().plusDays(7));
        req.setDuree(60);
        req.setCourseId(courseId);
        req.setTeacherId(teacherId);
        return req;
    }
}
