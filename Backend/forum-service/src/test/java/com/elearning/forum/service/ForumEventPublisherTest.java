package com.elearning.forum.service;

import com.elearning.forum.config.RabbitConfig;
import com.elearning.forum.event.ForumDomainEvent;
import com.elearning.forum.event.SkilloraEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.net.ConnectException;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ForumEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private EventLogService eventLogService;

    private ForumEventPublisher publisher;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        publisher = new ForumEventPublisher(rabbitTemplate, objectMapper, eventLogService);
    }

    @Test
    void publishSendsSkilloraEventAndLogsOk() {
        publisher.onDomainEvent(new ForumDomainEvent("forum.post.created", Map.of("postId", "p-1")));

        ArgumentCaptor<SkilloraEvent> captor = ArgumentCaptor.forClass(SkilloraEvent.class);
        verify(rabbitTemplate).convertAndSend(eq(RabbitConfig.EXCHANGE_NAME), eq("forum.post.created"), captor.capture());

        SkilloraEvent sent = captor.getValue();
        assertThat(sent.eventType()).isEqualTo("forum.post.created");
        assertThat(sent.producer()).isEqualTo("forum-service");
        assertThat(sent.payload()).containsEntry("postId", "p-1");

        verify(eventLogService).record(
                eq(sent.eventId()),
                eq("forum.post.created"),
                eq(EventLogService.DIRECTION_PUBLISHED),
                eq(EventLogService.STATUS_OK),
                eq(sent),
                eq(sent.occurredAt()));
    }

    @Test
    void publishLogsFailedAndDoesNotThrowOnAmqpException() {
        doThrow(new AmqpConnectException(new ConnectException("Connection refused")))
                .when(rabbitTemplate)
                .convertAndSend(eq(RabbitConfig.EXCHANGE_NAME), eq("forum.post.created"), any(Object.class));

        assertThatCode(() -> publisher.publish("forum.post.created", Map.of("postId", "p-2")))
                .doesNotThrowAnyException();

        verify(eventLogService).record(
                any(),
                eq("forum.post.created"),
                eq(EventLogService.DIRECTION_PUBLISHED),
                eq(EventLogService.STATUS_FAILED),
                any(SkilloraEvent.class),
                any());
    }
}
