package tn.esprit.skillora.payment.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.skillora.payment.config.PaymentMessagingConfig;
import tn.esprit.skillora.payment.service.ActivationFailedRefundService;

import java.io.IOException;

@Component
public class EnrollmentActivationFailedListener {

    private final ObjectMapper objectMapper;
    private final ActivationFailedRefundService refundService;

    public EnrollmentActivationFailedListener(ObjectMapper objectMapper,
                                               ActivationFailedRefundService refundService) {
        this.objectMapper = objectMapper;
        this.refundService = refundService;
    }

    @RabbitListener(queues = PaymentMessagingConfig.ACTIVATION_FAILED_QUEUE)
    public void onActivationFailed(Message message) {
        try {
            EnrollmentActivationFailedEvent event = objectMapper.readValue(
                    message.getBody(), EnrollmentActivationFailedEvent.class);
            refundService.refundIfActivationFailed(event);
        } catch (IOException exception) {
            throw new IllegalArgumentException("Invalid enrollment.activation_failed message", exception);
        }
    }
}
