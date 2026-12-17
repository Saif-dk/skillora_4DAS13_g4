package tn.esprit.skillora.payment.service;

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
import tn.esprit.skillora.payment.config.RabbitConfig;
import tn.esprit.skillora.payment.event.PaymentDomainEvent;
import tn.esprit.skillora.payment.event.PaymentSucceededPayload;
import tn.esprit.skillora.payment.event.SkilloraEvent;

import java.math.BigDecimal;
import java.net.ConnectException;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PaymentEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private EventLogService eventLogService;

    private PaymentEventPublisher publisher;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        publisher = new PaymentEventPublisher(rabbitTemplate, objectMapper, eventLogService);
    }

    @Test
    void publishPaymentSucceededSendsSkilloraEventAndLogsOk() {
        PaymentSucceededPayload payload = new PaymentSucceededPayload(
                10L, 5L, "student-1", 20L, new BigDecimal("49.90"), "EUR", Instant.now());

        publisher.onDomainEvent(new PaymentDomainEvent(RabbitConfig.PAYMENT_SUCCEEDED_ROUTING_KEY, payload));

        ArgumentCaptor<SkilloraEvent> captor = ArgumentCaptor.forClass(SkilloraEvent.class);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitConfig.EXCHANGE_NAME),
                eq(RabbitConfig.PAYMENT_SUCCEEDED_ROUTING_KEY),
                captor.capture());

        SkilloraEvent sent = captor.getValue();
        assertThat(sent.eventType()).isEqualTo("payment.succeeded");
        assertThat(sent.producer()).isEqualTo("payment-service");
        assertThat(sent.payload()).containsEntry("studentId", "student-1");

        verify(eventLogService).record(
                eq(sent.eventId()),
                eq(RabbitConfig.PAYMENT_SUCCEEDED_ROUTING_KEY),
                eq(EventLogService.DIRECTION_PUBLISHED),
                eq(EventLogService.STATUS_OK),
                eq(sent),
                eq(sent.occurredAt()));
    }

    @Test
    void publishLogsFailedAndDoesNotThrowOnAmqpException() {
        doThrow(new AmqpConnectException(new ConnectException("Connection refused")))
                .when(rabbitTemplate)
                .convertAndSend(eq(RabbitConfig.EXCHANGE_NAME), eq("payment.succeeded"), any(Object.class));

        PaymentSucceededPayload payload = new PaymentSucceededPayload(
                11L, 6L, "student-2", 21L, new BigDecimal("99.00"), "EUR", Instant.now());

        assertThatCode(() -> publisher.publish("payment.succeeded", payload))
                .doesNotThrowAnyException();

        verify(eventLogService).record(
                any(),
                eq("payment.succeeded"),
                eq(EventLogService.DIRECTION_PUBLISHED),
                eq(EventLogService.STATUS_FAILED),
                any(SkilloraEvent.class),
                any());
    }
}
