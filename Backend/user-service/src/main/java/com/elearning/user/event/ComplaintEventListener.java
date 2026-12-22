package com.elearning.user.event;

import com.elearning.user.config.RabbitMQConfig;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class ComplaintEventListener {

    private final IncomingEventService incomingEventService;

    public ComplaintEventListener(IncomingEventService incomingEventService) {
        this.incomingEventService = incomingEventService;
    }

    @RabbitListener(queues = RabbitMQConfig.COMPLAINT_EVENTS_QUEUE)
    public void onComplaintEvent(Message message) {
        incomingEventService.handleMessage(message);
    }
}
