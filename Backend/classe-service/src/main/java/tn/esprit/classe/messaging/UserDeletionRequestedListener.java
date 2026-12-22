package tn.esprit.classe.messaging;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.classe.config.RabbitMQConfig;
import tn.esprit.classe.dto.UserDeletionRequestedEvent;
import tn.esprit.classe.service.UserDeletionLifecycleService;

@Component
@RequiredArgsConstructor
public class UserDeletionRequestedListener {

    private final UserDeletionLifecycleService lifecycleService;

    @RabbitListener(queues = RabbitMQConfig.Q_USER_DELETION_REQUESTED)
    public void onUserDeletionRequested(UserDeletionRequestedEvent event) {
        lifecycleService.handleDeletionRequested(event);
    }
}
