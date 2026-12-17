package com.elearning.user.service;

import com.elearning.user.config.RabbitConfig;
import com.elearning.user.event.SkilloraEvent;
import com.elearning.user.event.UserLifecyclePayload;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class UserEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private EventLogService eventLogService;

    private UserEventPublisher publisher;

    @BeforeEach
    void setUp() {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        publisher = new UserEventPublisher(rabbitTemplate, eventLogService, mapper);
    }

    @Test
    void publishUserEvent_sendsWithExpectedRoutingKeyAndLogsOk() {
        UserLifecyclePayload payload = new UserLifecyclePayload("u1", "etu@test.com", "admin1");

        publisher.publishUserEvent(RabbitConfig.ROUTING_USER_DEACTIVATED, payload);

        ArgumentCaptor<SkilloraEvent> captor = ArgumentCaptor.forClass(SkilloraEvent.class);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitConfig.EXCHANGE_NAME),
                eq("user.deactivated"),
                captor.capture()
        );

        SkilloraEvent sent = captor.getValue();
        assertThat(sent.eventType()).isEqualTo("user.deactivated");
        assertThat(sent.producer()).isEqualTo("user-service");
        assertThat(sent.payload()).containsEntry("userId", "u1");

        verify(eventLogService).logEvent(
                eq(sent.eventId()), eq("user.deactivated"), eq("PUBLISHED"), eq("OK"), eq(sent), eq(sent.occurredAt()));
    }

    @Test
    void publishUserEvent_doesNotThrowAndLogsFailed_whenAmqpExceptionOccurs() {
        UserLifecyclePayload payload = new UserLifecyclePayload("u1", "etu@test.com", "admin1");
        doThrow(new AmqpConnectException(new ConnectException("Connection refused")))
                .when(rabbitTemplate).convertAndSend(eq(RabbitConfig.EXCHANGE_NAME), eq("user.activated"), any(Object.class));

        assertThatCode(() -> publisher.publishUserEvent(RabbitConfig.ROUTING_USER_ACTIVATED, payload))
                .doesNotThrowAnyException();

        verify(eventLogService).logEvent(
                any(), eq("user.activated"), eq("PUBLISHED"), eq("FAILED"), any(SkilloraEvent.class), any());
    }
}
