package tn.esprit.classe.service;

import feign.FeignException;
import feign.Request;
import feign.RequestTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.classe.client.CourseClient;
import tn.esprit.classe.client.CourseDto;
import tn.esprit.classe.dto.ClassroomRequest;
import tn.esprit.classe.dto.ClassroomResponse;
import tn.esprit.classe.exception.ConflictException;
import tn.esprit.classe.exception.ForbiddenOperationException;
import tn.esprit.classe.exception.ResourceNotFoundException;
import tn.esprit.classe.exception.ServiceUnavailableException;
import tn.esprit.classe.model.Classroom;
import tn.esprit.classe.repository.ClassroomRepository;
import tn.esprit.classe.repository.EnrollmentRepository;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClassroomServiceImplTest {

    @Mock
    private ClassroomRepository classroomRepository;
    @Mock
    private EnrollmentRepository enrollmentRepository;
    @Mock
    private CourseClient courseClient;
    @Mock
    private UserDirectoryService userDirectoryService;

    private ClassroomServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ClassroomServiceImpl(classroomRepository, enrollmentRepository, courseClient, userDirectoryService);
        service.setCourseCheckEnabled(true);
    }

    @Test
    void createSucceedsWhenCoursePublishedAndInstructorActive() {
        ClassroomRequest req = request();
        when(courseClient.getCourseById(10L)).thenReturn(new CourseDto(10L, "Java", "Desc", "PUBLISHED"));
        when(classroomRepository.save(any(Classroom.class))).thenAnswer(inv -> {
            Classroom c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });

        ClassroomResponse response = service.create(req);

        assertThat(response.getId()).isEqualTo(1L);
        verify(userDirectoryService).verifyTeacherOrAdmin("t1");
    }

    @Test
    void createThrows409WhenCourseNotPublished() {
        ClassroomRequest req = request();
        when(courseClient.getCourseById(10L)).thenReturn(new CourseDto(10L, "Java", "Desc", "DRAFT"));

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(ConflictException.class);
        verify(classroomRepository, never()).save(any());
    }

    @Test
    void createThrows404WhenCourseNotFound() {
        ClassroomRequest req = request();
        Request feignReq = Request.create(Request.HttpMethod.GET, "/api/v1/courses/10", Map.of(), null, StandardCharsets.UTF_8, new RequestTemplate());
        when(courseClient.getCourseById(10L))
                .thenThrow(new FeignException.NotFound("not found", feignReq, null, Map.of()));

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createThrows503WhenCourseServiceUnavailable() {
        ClassroomRequest req = request();
        when(courseClient.getCourseById(10L)).thenThrow(new RuntimeException("timeout"));

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void createThrows403WhenInstructorInactive() {
        ClassroomRequest req = request();
        doThrow(new ForbiddenOperationException("Compte désactivé"))
                .when(userDirectoryService).verifyTeacherOrAdmin("t1");

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(ForbiddenOperationException.class);
        verify(classroomRepository, never()).save(any());
    }

    private ClassroomRequest request() {
        ClassroomRequest r = new ClassroomRequest();
        r.setName("Classe A");
        r.setDescription("Desc");
        r.setCourseId(10L);
        r.setInstructorId("t1");
        r.setCapacity(25);
        return r;
    }
}
