package com.elearning.user.event;

import com.elearning.user.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UserDeletionCompletionListener {

    private final UserDeletionCompletionService completionService;

    @RabbitListener(queues = RabbitMQConfig.USER_DELETION_COMPLETIONS_QUEUE)
    public void onCompletion(UserDeletionCompletedEvent event) {
        completionService.handleCompletion(event);
    }
}
