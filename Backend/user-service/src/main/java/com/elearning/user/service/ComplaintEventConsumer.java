package com.elearning.user.service;

import com.elearning.user.config.RabbitConfig;
import com.elearning.user.event.ComplaintCreatedPayload;
import com.elearning.user.event.ComplaintReplyAddedPayload;
import com.elearning.user.event.ComplaintStatusChangedPayload;
import com.elearning.user.event.SkilloraEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class ComplaintEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(ComplaintEventConsumer.class);

    private final NotificationService notificationService;
    private final EventLogService eventLogService;
    private final ObjectMapper objectMapper;

    public ComplaintEventConsumer(NotificationService notificationService,
                                  EventLogService eventLogService,
                                  ObjectMapper objectMapper) {
        this.notificationService = notificationService;
        this.eventLogService = eventLogService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitConfig.USER_COMPLAINT_QUEUE)
    public void handleComplaintEvent(SkilloraEvent event) {
        if (event == null || event.eventId() == null) {
            log.warn("Received null or malformed complaint event");
            return;
        }

        if (eventLogService.isAlreadyReceived(event.eventId())) {
            log.debug("Duplicate complaint event ignored: {}", event.eventId());
            eventLogService.logEvent(
                    event.eventId(), event.eventType(), "RECEIVED", "DUPLICATE", event, event.occurredAt());
            return;
        }

        switch (event.eventType()) {
            case "complaint.created" -> {
                ComplaintCreatedPayload payload = objectMapper.convertValue(event.payload(), ComplaintCreatedPayload.class);
                notificationService.createNotification(
                        payload.studentId(),
                        event.eventType(),
                        "Votre réclamation " + payload.reference() + " a été enregistrée.",
                        payload.reference()
                );
            }
            case "complaint.status.changed" -> {
                ComplaintStatusChangedPayload payload = objectMapper.convertValue(event.payload(), ComplaintStatusChangedPayload.class);
                notificationService.createNotification(
                        payload.studentId(),
                        event.eventType(),
                        "Votre réclamation " + payload.reference() + " est passée au statut " + payload.newStatus() + ".",
                        payload.reference()
                );
            }
            case "complaint.reply.added" -> {
                ComplaintReplyAddedPayload payload = objectMapper.convertValue(event.payload(), ComplaintReplyAddedPayload.class);
                if ("ADMIN".equalsIgnoreCase(payload.replyAuthorRole())) {
                    notificationService.createNotification(
                            payload.studentId(),
                            event.eventType(),
                            "Une réponse a été ajoutée à votre réclamation " + payload.reference() + ".",
                            payload.reference()
                    );
                }
            }
            default -> log.warn("Unhandled complaint event type: {}", event.eventType());
        }

        eventLogService.logEvent(event.eventId(), event.eventType(), "RECEIVED", "OK", event, event.occurredAt());
    }
}
