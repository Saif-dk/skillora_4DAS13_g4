package tn.esprit.examen.messaging;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.examen.config.RabbitMQConfig;
import tn.esprit.examen.dto.UserDeletionRequestedEvent;
import tn.esprit.examen.service.UserDeletionLifecycleService;

@Component
@RequiredArgsConstructor
public class UserDeletionRequestedListener {

    private final UserDeletionLifecycleService userDeletionLifecycleService;

    @RabbitListener(queues = RabbitMQConfig.USER_DELETION_REQUESTED_QUEUE)
    public void onUserDeletionRequested(UserDeletionRequestedEvent event) {
        userDeletionLifecycleService.handleUserDeletionRequested(event);
    }
}
