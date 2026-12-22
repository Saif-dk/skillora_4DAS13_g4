package com.skillora.course.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillora.course.config.RabbitMQConfig;
import com.skillora.course.domain.entity.OutboxEvent;
import com.skillora.course.repository.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CourseEventPublisherTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;
    @Mock
    private org.springframework.amqp.rabbit.core.RabbitTemplate rabbitTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Test
    void publishCourseUnpublishedQueuesOutboxEvent() {
        CourseEventPublisher publisher = new CourseEventPublisher(rabbitTemplate, outboxEventRepository, objectMapper, true, "skillora-course-service");

        publisher.publishCourseUnpublished(10L, "UNPUBLISHED");

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(captor.capture());
        OutboxEvent saved = captor.getValue();
        assertThat(saved.getEventType()).isEqualTo("CourseUnpublished");
        assertThat(saved.getRoutingKey()).isEqualTo(RabbitMQConfig.COURSE_UNPUBLISHED_ROUTING_KEY);
        assertThat(saved.getPayload()).contains("\"courseId\":10").contains("\"reason\":\"UNPUBLISHED\"");
        assertThat(saved.getPublishedAt()).isNull();
    }
}
