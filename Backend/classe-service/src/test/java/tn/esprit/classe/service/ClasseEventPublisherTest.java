package tn.esprit.classe.service;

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
import tn.esprit.classe.config.RabbitMQConfig;
import tn.esprit.classe.event.SkilloraEvent;

import java.net.ConnectException;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ClasseEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private EventLogService eventLogService;

    private ClasseEventPublisher publisher;

    @BeforeEach
    void setUp() {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        publisher = new ClasseEventPublisher(rabbitTemplate, eventLogService, mapper);
    }

    @Test
    void publish_sendsWithRoutingKeyAndLogsOk() {
        publisher.publish("class.created", Map.of("classId", 1L));

        ArgumentCaptor<SkilloraEvent> captor = ArgumentCaptor.forClass(SkilloraEvent.class);
        verify(rabbitTemplate).convertAndSend(eq(RabbitMQConfig.EXCHANGE_NAME), eq("class.created"), captor.capture());
        assertThat(captor.getValue().eventType()).isEqualTo("class.created");
        verify(eventLogService).logEvent(any(), eq("class.created"), eq("PUBLISHED"), eq("OK"), any(), any());
    }

    @Test
    void publish_doesNotThrowAndLogsFailed_onAmqpException() {
        doThrow(new AmqpConnectException(new ConnectException("Connection refused")))
                .when(rabbitTemplate).convertAndSend(eq(RabbitMQConfig.EXCHANGE_NAME), eq("class.created"), any(Object.class));

        assertThatCode(() -> publisher.publish("class.created", Map.of("classId", 1L)))
                .doesNotThrowAnyException();

        verify(eventLogService).logEvent(any(), eq("class.created"), eq("PUBLISHED"), eq("FAILED"), any(), any());
    }
}
