package tn.esprit.examen.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.examen.exception.BusinessException;
import tn.esprit.examen.exception.ConflictException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourseCommunicationServiceTest {

    @Mock CourseClient courseClient;

    @Test
    void malformedCourseIdIsRejectedBeforeFeignCall() {
        tn.esprit.examen.service.CourseCommunicationService service =
                new tn.esprit.examen.service.CourseCommunicationService(courseClient);

        assertThrows(BusinessException.class, () -> service.verifierCours("not-a-number"));

        verifyNoInteractions(courseClient);
    }

    @Test
    void archivedCourseIsRejected() {
        tn.esprit.examen.service.CourseCommunicationService service =
                new tn.esprit.examen.service.CourseCommunicationService(courseClient);
        when(courseClient.findById(12L)).thenReturn(new CourseDto(
                12L, "Archived", null, null, null, "ARCHIVED",
                new BigDecimal("100.00"), 7L));

        assertThrows(ConflictException.class, () -> service.verifierCours("12"));

        verify(courseClient).findById(12L);
    }
}
