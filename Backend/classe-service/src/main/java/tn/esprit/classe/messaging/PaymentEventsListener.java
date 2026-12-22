package tn.esprit.classe.messaging;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.classe.config.RabbitMQConfig;
import tn.esprit.classe.dto.EventEnvelope;
import tn.esprit.classe.service.PaymentEventService;

@Component
@RequiredArgsConstructor
public class PaymentEventsListener {

    private final PaymentEventService paymentEventService;

    @RabbitListener(queues = RabbitMQConfig.Q_PAYMENT_SUCCEEDED)
    public void onPaymentSucceeded(EventEnvelope event) {
        paymentEventService.handlePaymentSucceeded(event);
    }

    @RabbitListener(queues = RabbitMQConfig.Q_PAYMENT_FAILED)
    public void onPaymentFailed(EventEnvelope event) {
        paymentEventService.handlePaymentFailed(event);
    }

    @RabbitListener(queues = RabbitMQConfig.Q_PAYMENT_REFUNDED)
    public void onPaymentRefunded(EventEnvelope event) {
        paymentEventService.handlePaymentRefunded(event);
    }
}
