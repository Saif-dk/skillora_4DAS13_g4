package com.elearning.complaint.service;

import com.elearning.complaint.config.RabbitConfig;
import com.elearning.complaint.event.ComplaintCreatedPayload;
import com.elearning.complaint.event.SkilloraEvent;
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
class ComplaintEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private EventLogService eventLogService;

    private ComplaintEventPublisher publisher;

    @BeforeEach
    void setUp() {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        publisher = new ComplaintEventPublisher(rabbitTemplate, eventLogService, mapper);
    }

    @Test
    void publish_sendsEventWithExpectedRoutingKeyAndLogsOk() {
        ComplaintCreatedPayload payload = new ComplaintCreatedPayload("c1", "REC-12345678", "u1", "PAIEMENT");

        publisher.publish(RabbitConfig.ROUTING_COMPLAINT_CREATED, payload);

        ArgumentCaptor<SkilloraEvent> eventCaptor = ArgumentCaptor.forClass(SkilloraEvent.class);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitConfig.EXCHANGE_NAME),
                eq(RabbitConfig.ROUTING_COMPLAINT_CREATED),
                eventCaptor.capture()
        );

        SkilloraEvent sent = eventCaptor.getValue();
        assertThat(sent.eventType()).isEqualTo("complaint.created");
        assertThat(sent.producer()).isEqualTo("complaint-service");
        assertThat(sent.payload()).containsEntry("reference", "REC-12345678");

        verify(eventLogService).logEvent(
                eq(sent.eventId()),
                eq("complaint.created"),
                eq("PUBLISHED"),
                eq("OK"),
                eq(sent),
                eq(sent.occurredAt())
        );
    }

    @Test
    void publish_doesNotThrowAndLogsFailed_whenAmqpExceptionOccurs() {
        ComplaintCreatedPayload payload = new ComplaintCreatedPayload("c1", "REC-12345678", "u1", "PAIEMENT");
        doThrow(new AmqpConnectException(new ConnectException("Connection refused")))
                .when(rabbitTemplate).convertAndSend(eq(RabbitConfig.EXCHANGE_NAME), eq("complaint.created"), any(Object.class));

        assertThatCode(() -> publisher.publish(RabbitConfig.ROUTING_COMPLAINT_CREATED, payload))
                .doesNotThrowAnyException();

        verify(eventLogService).logEvent(
                any(),
                eq("complaint.created"),
                eq("PUBLISHED"),
                eq("FAILED"),
                any(SkilloraEvent.class),
                any()
        );
    }
}
