package tn.esprit.skillora.payment.messaging;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.skillora.payment.config.PaymentMessagingConfig;
import tn.esprit.skillora.payment.service.UserDeletionLifecycleService;

@Component
public class UserDeletionRequestedListener {

    private final UserDeletionLifecycleService lifecycleService;

    public UserDeletionRequestedListener(UserDeletionLifecycleService lifecycleService) {
        this.lifecycleService = lifecycleService;
    }

    @RabbitListener(queues = PaymentMessagingConfig.USER_DELETION_QUEUE)
    public void onUserDeletionRequested(UserDeletionRequestedEvent event) {
        lifecycleService.handleDeletionRequested(event);
    }
}
