package com.skillora.course.event;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import com.skillora.course.config.RabbitMQConfig;
import com.skillora.course.service.UserDeletionLifecycleService;

@Component
public class UserDeletionRequestedListener {

    private final UserDeletionLifecycleService lifecycleService;

    public UserDeletionRequestedListener(UserDeletionLifecycleService lifecycleService) {
        this.lifecycleService = lifecycleService;
    }

    @RabbitListener(queues = RabbitMQConfig.USER_DELETION_QUEUE)
    public void onUserDeletionRequested(UserDeletionRequestedEvent event) {
        lifecycleService.handleDeletionRequested(event);
    }
}
