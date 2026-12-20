package com.elearning.user.event;

import com.elearning.user.config.RabbitMQConfig;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationEventListener {

    private final IncomingEventService incomingEventService;

    public NotificationEventListener(IncomingEventService incomingEventService) {
        this.incomingEventService = incomingEventService;
    }

    @RabbitListener(queues = RabbitMQConfig.NOTIFICATIONS_QUEUE)
    public void onNotificationEvent(Message message) {
        incomingEventService.handleMessage(message);
    }
}
