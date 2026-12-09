package tn.esprit.skillora.payment.messaging;

import tn.esprit.skillora.payment.config.PaymentMessagingConfig;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class PaymentSucceededPublisherTest {

    @Test
    void publishesCourseAndClasseMessagesWithTheSharedEventId() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        PaymentSucceededPublisher publisher = new PaymentSucceededPublisher(rabbitTemplate);
        PaymentSucceededDomainEvent event = new PaymentSucceededDomainEvent(
                "event-1", 10L, 20L, "student-1", 30L,
                new BigDecimal("49.99"), "EUR", Instant.parse("2026-12-09T12:00:00Z"));

        publisher.publish(event);

        ArgumentCaptor<CoursePaymentSucceededEvent> courseMessage =
                ArgumentCaptor.forClass(CoursePaymentSucceededEvent.class);
        ArgumentCaptor<ClassePaymentSucceededEvent> classeMessage =
                ArgumentCaptor.forClass(ClassePaymentSucceededEvent.class);
        verify(rabbitTemplate).convertAndSend(
                eq(PaymentMessagingConfig.COURSE_EXCHANGE),
                eq(PaymentMessagingConfig.PAYMENT_SUCCEEDED_ROUTING_KEY),
                courseMessage.capture());
        verify(rabbitTemplate).convertAndSend(
                eq(PaymentMessagingConfig.CLASSE_EXCHANGE),
                eq(PaymentMessagingConfig.PAYMENT_SUCCEEDED_ROUTING_KEY),
                classeMessage.capture());
        assertEquals("event-1", courseMessage.getValue().eventId());
        assertEquals("student-1", courseMessage.getValue().studentId());
        assertEquals("event-1", classeMessage.getValue().eventId());
        assertEquals("10", classeMessage.getValue().data().paymentId());
        assertEquals("student-1", classeMessage.getValue().data().studentId());
    }
}
