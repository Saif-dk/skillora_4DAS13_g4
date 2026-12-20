package com.elearning.user.event;

import com.elearning.user.model.Notification;
import com.elearning.user.model.ProcessedEvent;
import com.elearning.user.repository.NotificationRepository;
import com.elearning.user.repository.ProcessedEventRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;

@Service
public class IncomingEventService {

    private static final Logger log = LoggerFactory.getLogger(IncomingEventService.class);
    public static final String CONSUMER = "user-service";

    private final ObjectMapper objectMapper;
    private final ProcessedEventRepository processedEventRepository;
    private final NotificationRepository notificationRepository;

    public IncomingEventService(
            ObjectMapper objectMapper,
            ProcessedEventRepository processedEventRepository,
            NotificationRepository notificationRepository) {
        this.objectMapper = objectMapper;
        this.processedEventRepository = processedEventRepository;
        this.notificationRepository = notificationRepository;
    }

    public void handleMessage(Message message) {
        JsonNode root = parseEnvelope(message);
        String eventId = textOrNull(root, "eventId");
        String eventType = textOrNull(root, "eventType");

        if (isBlank(eventId) || isBlank(eventType)) {
            throw new AmqpRejectAndDontRequeueException(
                    "Invalid event envelope: eventId and eventType are required");
        }

        ProcessedEvent marker = ProcessedEvent.builder()
                .eventId(eventId)
                .eventType(eventType)
                .consumer(CONSUMER)
                .status("RECEIVED")
                .processedAt(Instant.now())
                .build();

        try {
            processedEventRepository.save(marker);
        } catch (DuplicateKeyException ex) {
            log.info("DUPLICATE event ignored eventId={} eventType={} consumer={}", eventId, eventType, CONSUMER);
            return;
        }

        try {
            JsonNode data = root.path("data");
            Optional<String> recipient = resolveRecipient(eventType, data);
            if (recipient.isEmpty()) {
                log.warn("No identifiable recipient for eventId={} eventType={}; marking IGNORED", eventId, eventType);
                marker.setStatus("IGNORED");
                processedEventRepository.save(marker);
                return;
            }

            Notification notification = Notification.builder()
                    .recipientUserId(recipient.get())
                    .type(eventType)
                    .message(buildMessage(eventType, data))
                    .eventId(eventId)
                    .read(false)
                    .createdAt(Instant.now())
                    .build();
            notificationRepository.save(notification);
            log.info("Notification created eventId={} eventType={} recipient={}",
                    eventId, eventType, recipient.get());
        } catch (Exception ex) {
            // Compensation: remove idempotency marker so Spring AMQP retry can replay this event.
            try {
                processedEventRepository.deleteByEventIdAndConsumer(eventId, CONSUMER);
            } catch (Exception cleanupEx) {
                log.error("Failed to remove processed_events marker for eventId={}: {}",
                        eventId, cleanupEx.getClass().getSimpleName());
            }
            throw ex;
        }
    }

    private JsonNode parseEnvelope(Message message) {
        if (message == null || message.getBody() == null || message.getBody().length == 0) {
            throw new AmqpRejectAndDontRequeueException("Empty RabbitMQ message body");
        }
        try {
            return objectMapper.readTree(message.getBody());
        } catch (Exception ex) {
            throw new AmqpRejectAndDontRequeueException("Invalid JSON payload in RabbitMQ message", ex);
        }
    }

    /**
     * Resolves the notification recipient strictly from verified producer contracts.
     * - payment-service (PaymentEventData): payment.succeeded, payment.failed, payment.refunded -> data.studentId.
     * - Producers not yet implemented (complaint, class, course, exam, forum): return empty -> WARN + IGNORED.
     */
    private Optional<String> resolveRecipient(String eventType, JsonNode data) {
        if (data == null || data.isMissingNode() || data.isNull()) {
            return Optional.empty();
        }
        return switch (eventType) {
            case "PaymentSucceeded", "PaymentFailed", "PaymentRefunded" ->
                    nonBlankOptional(textOrNull(data, "studentId"));
            default -> Optional.empty();
        };
    }

    private String buildMessage(String eventType, JsonNode data) {
        return switch (eventType) {
            case "PaymentSucceeded" -> "Paiement confirmé"
                    + amountSuffix(data) + ".";
            case "PaymentFailed" -> "Paiement échoué"
                    + optionalSuffix(" (", textOrNull(data, "reasonCode"), ")") + ".";
            case "PaymentRefunded" -> "Remboursement effectué"
                    + amountSuffix(data) + ".";
            default -> "Nouvel événement : " + eventType;
        };
    }

    private static String amountSuffix(JsonNode data) {
        String amount = textOrNull(data, "amount");
        String currency = textOrNull(data, "currency");
        if (isBlank(amount)) {
            return "";
        }
        return " (" + amount + (isBlank(currency) ? "" : " " + currency) + ")";
    }

    private static String optionalSuffix(String prefix, String value, String suffix) {
        return isBlank(value) ? "" : prefix + value + suffix;
    }

    private static Optional<String> nonBlankOptional(String value) {
        return isBlank(value) ? Optional.empty() : Optional.of(value);
    }

    private static String textOrNull(JsonNode node, String field) {
        if (node == null || !node.hasNonNull(field)) {
            return null;
        }
        JsonNode value = node.get(field);
        return value.isValueNode() ? value.asText() : null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
