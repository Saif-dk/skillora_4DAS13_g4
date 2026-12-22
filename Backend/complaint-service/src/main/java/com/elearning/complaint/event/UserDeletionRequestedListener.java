package com.elearning.complaint.event;

import com.elearning.complaint.config.RabbitMQConfig;
import com.elearning.complaint.dto.UserDeletionRequestedEvent;
import com.elearning.complaint.service.UserDeletionLifecycleService;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UserDeletionRequestedListener {

    private final UserDeletionLifecycleService lifecycleService;

    @RabbitListener(queues = RabbitMQConfig.USER_DELETION_QUEUE)
    public void onUserDeletionRequested(UserDeletionRequestedEvent event) {
        lifecycleService.handleDeletionRequested(event);
    }
}
