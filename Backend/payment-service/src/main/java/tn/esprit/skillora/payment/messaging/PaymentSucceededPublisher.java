package tn.esprit.skillora.payment.messaging;

import tn.esprit.skillora.payment.config.PaymentMessagingConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Component
public class PaymentSucceededPublisher {

    private static final Logger log = LoggerFactory.getLogger(PaymentSucceededPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public PaymentSucceededPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(PaymentSucceededDomainEvent event) {
        publishToCourse(event);
        publishToClasse(event);
    }

    private void publishToCourse(PaymentSucceededDomainEvent event) {
        CoursePaymentSucceededEvent message = new CoursePaymentSucceededEvent(
                event.eventId(), event.paymentId(), event.enrollmentId(), event.studentId(),
                event.courseId(), event.amount(), event.currency(),
                LocalDateTime.ofInstant(event.occurredAt(), ZoneOffset.UTC));
        try {
            rabbitTemplate.convertAndSend(
                    PaymentMessagingConfig.COURSE_EXCHANGE,
                    PaymentMessagingConfig.PAYMENT_SUCCEEDED_ROUTING_KEY,
                    message);
        } catch (AmqpException exception) {
            log.error("Failed to publish payment success to Course eventId={} paymentId={}",
                    event.eventId(), event.paymentId(), exception);
        }
    }

    private void publishToClasse(PaymentSucceededDomainEvent event) {
        PaymentSucceededData data = new PaymentSucceededData(
                String.valueOf(event.paymentId()), event.enrollmentId(), event.studentId(),
                event.amount(), event.currency());
        ClassePaymentSucceededEvent message = new ClassePaymentSucceededEvent(
                event.eventId(), "PaymentSucceeded", event.occurredAt().toString(), data);
        try {
            rabbitTemplate.convertAndSend(
                    PaymentMessagingConfig.CLASSE_EXCHANGE,
                    PaymentMessagingConfig.PAYMENT_SUCCEEDED_ROUTING_KEY,
                    message);
        } catch (AmqpException exception) {
            log.error("Failed to publish payment success to Classe eventId={} paymentId={}",
                    event.eventId(), event.paymentId(), exception);
        }
    }
}
