package com.skillora.course.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.skillora.course.config.RabbitMQConfig;
import com.skillora.course.service.EventLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class CourseEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private EventLogService eventLogService;

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    }

    @Test
    void publishCourseCreatedSendsSkilloraEventAndLogsOk() {
        CourseEventPublisher publisher = new CourseEventPublisher(rabbitTemplate, objectMapper, eventLogService, true);
        CourseCreatedEvent payload = new CourseCreatedEvent(
                "evt-1",
                10L,
                "Java",
                "teacher-55",
                LocalDateTime.of(2026, 11, 24, 10, 0));

        publisher.onDomainEvent(new CourseDomainEvent(RabbitMQConfig.COURSE_CREATED_ROUTING_KEY, payload));

        ArgumentCaptor<SkilloraEvent> captor = ArgumentCaptor.forClass(SkilloraEvent.class);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.SKILLORA_EXCHANGE),
                eq(RabbitMQConfig.COURSE_CREATED_ROUTING_KEY),
                captor.capture());

        SkilloraEvent sent = captor.getValue();
        assertThat(sent.eventType()).isEqualTo("course.created");
        assertThat(sent.producer()).isEqualTo("course-service");
        assertThat(sent.payload()).containsEntry("courseId", 10L);
        assertThat(sent.payload()).containsEntry("teacherId", "teacher-55");

        verify(eventLogService).record(
                eq(sent.eventId()),
                eq(RabbitMQConfig.COURSE_CREATED_ROUTING_KEY),
                eq(EventLogService.DIRECTION_PUBLISHED),
                eq(EventLogService.STATUS_OK),
                eq(sent),
                eq(sent.occurredAt()));
    }

    @Test
    void publishLogsFailedAndDoesNotThrowWhenBrokerUnavailable() {
        CourseEventPublisher publisher = new CourseEventPublisher(rabbitTemplate, objectMapper, eventLogService, true);
        CourseCreatedEvent payload = new CourseCreatedEvent(
                "evt-err",
                12L,
                "Spring",
                "teacher-55",
                LocalDateTime.of(2026, 11, 24, 10, 5));

        doThrow(new AmqpConnectException(new RuntimeException("Connection refused")))
                .when(rabbitTemplate)
                .convertAndSend(eq(RabbitMQConfig.SKILLORA_EXCHANGE), eq(RabbitMQConfig.COURSE_CREATED_ROUTING_KEY), any(SkilloraEvent.class));

        assertDoesNotThrow(() -> publisher.publish(RabbitMQConfig.COURSE_CREATED_ROUTING_KEY, payload));

        verify(eventLogService).record(
                any(),
                eq(RabbitMQConfig.COURSE_CREATED_ROUTING_KEY),
                eq(EventLogService.DIRECTION_PUBLISHED),
                eq(EventLogService.STATUS_FAILED),
                any(SkilloraEvent.class),
                any());
    }

    @Test
    void publishSkipsEventWhenDisabled() {
        CourseEventPublisher publisher = new CourseEventPublisher(rabbitTemplate, objectMapper, eventLogService, false);
        CourseCreatedEvent payload = new CourseCreatedEvent(
                "evt-2",
                11L,
                "Angular",
                "teacher-55",
                LocalDateTime.of(2026, 11, 24, 10, 1));

        publisher.publish(RabbitMQConfig.COURSE_CREATED_ROUTING_KEY, payload);

        verifyNoInteractions(rabbitTemplate);
        verifyNoInteractions(eventLogService);
    }
}
