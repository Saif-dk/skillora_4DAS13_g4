package com.elearning.user.service;

import com.elearning.user.config.RabbitConfig;
import com.elearning.user.event.ClassEnrollmentNotificationPayload;
import com.elearning.user.event.CourseNotificationPayload;
import com.elearning.user.event.ExamNotificationPayload;
import com.elearning.user.event.ForumNotificationPayload;
import com.elearning.user.event.PaymentNotificationPayload;
import com.elearning.user.event.SkilloraEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class NotificationHubConsumer {

    private static final Logger log = LoggerFactory.getLogger(NotificationHubConsumer.class);

    private final NotificationService notificationService;
    private final EventLogService eventLogService;
    private final ObjectMapper objectMapper;

    public NotificationHubConsumer(NotificationService notificationService,
                                   EventLogService eventLogService,
                                   ObjectMapper objectMapper) {
        this.notificationService = notificationService;
        this.eventLogService = eventLogService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitConfig.USER_NOTIFICATIONS_QUEUE)
    public void handleNotificationEvent(SkilloraEvent event) {
        if (event == null || event.eventId() == null || event.eventType() == null) {
            log.warn("Événement Skillora invalide ou sans eventId ignoré dans user-service.notifications");
            return;
        }

        if (eventLogService.isAlreadyReceived(event.eventId())) {
            log.debug("Événement notification dupliqué ignoré : {}", event.eventId());
            eventLogService.logEvent(
                    event.eventId(), event.eventType(), "RECEIVED", "DUPLICATE", event, event.occurredAt());
            return;
        }

        String type = event.eventType();
        if (type.startsWith("payment.")) {
            handlePaymentFamily(event);
        } else if (type.startsWith("class.")) {
            handleClassFamily(event);
        } else if (type.startsWith("course.")) {
            handleCourseFamily(event);
        } else if (type.startsWith("exam.")) {
            handleExamFamily(event);
        } else if (type.startsWith("forum.")) {
            handleForumFamily(event);
        } else {
            log.debug("Événement non géré sur user-service.notifications : {}", type);
        }

        eventLogService.logEvent(
                event.eventId(), event.eventType(), "RECEIVED", "OK", event, event.occurredAt());
    }

    private void handlePaymentFamily(SkilloraEvent event) {
        PaymentNotificationPayload p = objectMapper.convertValue(event.payload(), PaymentNotificationPayload.class);
        if (p == null || isBlank(p.studentId())) {
            return;
        }
        String amountText = formatAmount(p.amount());
        String currency = !isBlank(p.currency()) ? p.currency().trim().toUpperCase() : "TND";
        String ref = p.paymentId() != null ? String.valueOf(p.paymentId()) : null;

        switch (event.eventType()) {
            case "payment.succeeded" -> notificationService.createNotification(
                    p.studentId(),
                    event.eventType(),
                    "Votre paiement de " + amountText + " " + currency + " a été confirmé.",
                    ref
            );
            case "payment.failed" -> notificationService.createNotification(
                    p.studentId(),
                    event.eventType(),
                    "Votre paiement de " + amountText + " " + currency + " a échoué.",
                    ref
            );
            case "payment.refunded" -> notificationService.createNotification(
                    p.studentId(),
                    event.eventType(),
                    "Votre paiement de " + amountText + " " + currency + " a été remboursé.",
                    ref
            );
            default -> log.debug("Événement paiement ignoré : {}", event.eventType());
        }
    }

    private void handleClassFamily(SkilloraEvent event) {
        ClassEnrollmentNotificationPayload p =
                objectMapper.convertValue(event.payload(), ClassEnrollmentNotificationPayload.class);
        if (p == null || isBlank(p.studentId())) {
            return;
        }
        String classRef = p.classId() != null
                ? String.valueOf(p.classId())
                : (p.enrollmentId() != null ? String.valueOf(p.enrollmentId()) : "?");
        switch (event.eventType()) {
            case "class.enrollment.activated" -> notificationService.createNotification(
                    p.studentId(),
                    event.eventType(),
                    "Votre inscription à la classe " + classRef + " est active.",
                    classRef
            );
            case "class.enrollment.cancelled" -> notificationService.createNotification(
                    p.studentId(),
                    event.eventType(),
                    "Votre inscription à la classe " + classRef + " a été annulée.",
                    classRef
            );
            default -> log.debug("Événement classe journalisé : {}", event.eventType());
        }
    }

    private void handleCourseFamily(SkilloraEvent event) {
        CourseNotificationPayload p = objectMapper.convertValue(event.payload(), CourseNotificationPayload.class);
        if (p == null || isBlank(p.teacherId())) {
            return;
        }
        String label = !isBlank(p.title()) ? p.title() : ("#" + p.courseId());
        String ref = p.courseId() != null ? String.valueOf(p.courseId()) : null;
        switch (event.eventType()) {
            case "course.published" -> notificationService.createNotification(
                    p.teacherId(),
                    event.eventType(),
                    "Votre cours " + label + " a été publié.",
                    ref
            );
            case "course.archived" -> notificationService.createNotification(
                    p.teacherId(),
                    event.eventType(),
                    "Votre cours " + label + " a été archivé.",
                    ref
            );
            case "course.deleted" -> notificationService.createNotification(
                    p.teacherId(),
                    event.eventType(),
                    "Votre cours " + label + " a été supprimé.",
                    ref
            );
            default -> log.debug("Événement cours journalisé : {}", event.eventType());
        }
    }

    private void handleExamFamily(SkilloraEvent event) {
        ExamNotificationPayload p = objectMapper.convertValue(event.payload(), ExamNotificationPayload.class);
        if (p == null || isBlank(p.studentId())) {
            return;
        }
        String examRef = !isBlank(p.examId()) ? p.examId() : (!isBlank(p.examenId()) ? p.examenId() : "?");
        if ("exam.graded".equals(event.eventType())) {
            String score = formatDouble(p.score());
            String maxScore = formatDouble(p.maxScore());
            notificationService.createNotification(
                    p.studentId(),
                    event.eventType(),
                    "Votre note à l'examen " + examRef + " : " + score + "/" + maxScore + ".",
                    examRef
            );
        }
    }

    private void handleForumFamily(SkilloraEvent event) {
        ForumNotificationPayload p = objectMapper.convertValue(event.payload(), ForumNotificationPayload.class);
        if (p == null || isBlank(p.authorId())) {
            return;
        }
        if ("forum.post.moderated".equals(event.eventType())) {
            notificationService.createNotification(
                    p.authorId(),
                    event.eventType(),
                    "Votre publication a été modérée.",
                    p.postId()
            );
        }
    }

    private String formatAmount(BigDecimal amount) {
        if (amount == null) {
            return "0";
        }
        return amount.stripTrailingZeros().toPlainString();
    }

    private String formatDouble(Double val) {
        if (val == null) {
            return "0";
        }
        if (val == Math.rint(val)) {
            return String.valueOf(val.longValue());
        }
        return String.valueOf(val);
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
