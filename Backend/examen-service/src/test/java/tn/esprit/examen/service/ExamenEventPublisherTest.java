package tn.esprit.examen.service;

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
import tn.esprit.examen.config.RabbitConfig;
import tn.esprit.examen.event.ExamenDomainEvent;
import tn.esprit.examen.event.SkilloraEvent;

import java.net.ConnectException;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ExamenEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private EventLogService eventLogService;

    private ExamenEventPublisher publisher;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        publisher = new ExamenEventPublisher(rabbitTemplate, objectMapper, eventLogService);
    }

    @Test
    void publishSendsSkilloraEventAndLogsOk() {
        publisher.onDomainEvent(new ExamenDomainEvent("exam.published", Map.of("examenId", "ex-1")));

        ArgumentCaptor<SkilloraEvent> captor = ArgumentCaptor.forClass(SkilloraEvent.class);
        verify(rabbitTemplate).convertAndSend(eq(RabbitConfig.EXCHANGE_NAME), eq("exam.published"), captor.capture());
        SkilloraEvent sent = captor.getValue();
        assertThat(sent.eventType()).isEqualTo("exam.published");
        assertThat(sent.producer()).isEqualTo("examen-service");
        assertThat(sent.payload()).containsEntry("examenId", "ex-1");

        verify(eventLogService).record(
                eq(sent.eventId()),
                eq("exam.published"),
                eq(EventLogService.DIRECTION_PUBLISHED),
                eq(EventLogService.STATUS_OK),
                eq(sent),
                eq(sent.occurredAt()));
    }

    @Test
    void publishLogsFailedAndDoesNotThrowOnAmqpException() {
        doThrow(new AmqpConnectException(new ConnectException("Connection refused")))
                .when(rabbitTemplate)
                .convertAndSend(eq(RabbitConfig.EXCHANGE_NAME), eq("exam.published"), any(Object.class));

        assertThatCode(() -> publisher.publish("exam.published", Map.of("examenId", "ex-2")))
                .doesNotThrowAnyException();

        verify(eventLogService).record(
                any(),
                eq("exam.published"),
                eq(EventLogService.DIRECTION_PUBLISHED),
                eq(EventLogService.STATUS_FAILED),
                any(SkilloraEvent.class),
                any());
    }
}
