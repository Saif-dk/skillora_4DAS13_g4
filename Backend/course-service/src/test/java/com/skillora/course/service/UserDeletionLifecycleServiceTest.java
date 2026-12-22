package com.skillora.course.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillora.course.domain.entity.Course;
import com.skillora.course.domain.enumeration.CourseStatus;
import com.skillora.course.event.UserDeletionRequestedEvent;
import com.skillora.course.repository.CourseRepository;
import com.skillora.course.repository.OutboxEventRepository;
import com.skillora.course.repository.ProcessedEventRepository;
import com.skillora.course.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserDeletionLifecycleServiceTest {

    @Mock CourseRepository courseRepository;
    @Mock ProcessedEventRepository processedEventRepository;
    @Mock OutboxEventRepository outboxEventRepository;

    @Test
    void teacherDeletionArchivesOwnedCoursesUsingExistingIdMapping() {
        String userId = "64f1a2b3c4d5e6f7a8b9c0d1";
        Long numericId = JwtService.resolveNumericId(userId);
        Course course = new Course();
        course.setStatus(CourseStatus.PUBLISHED);
        when(courseRepository.findByTeacherId(numericId)).thenReturn(List.of(course));

        UserDeletionLifecycleService service = new UserDeletionLifecycleService(
                courseRepository, processedEventRepository,
                outboxEventRepository, new ObjectMapper());

        service.handleDeletionRequested(event(userId));

        assertEquals(CourseStatus.ARCHIVED, course.getStatus());
        verify(courseRepository).save(course);
    }

    private UserDeletionRequestedEvent event(String userId) {
        return new UserDeletionRequestedEvent(
                "event-1", "UserDeletionRequested", 1, Instant.now(),
                "skillora-user-service", "correlation-1",
                new UserDeletionRequestedEvent.Data(
                        userId, "TEACHER", "deletion-1", Instant.now()));
    }
}
