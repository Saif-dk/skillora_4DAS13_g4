package com.elearning.user.service;

import com.elearning.user.event.SkilloraEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationHubConsumerTest {

    @Mock
    private NotificationService notificationService;

    @Mock
    private EventLogService eventLogService;

    private NotificationHubConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new NotificationHubConsumer(notificationService, eventLogService, new ObjectMapper());
    }

    @Test
    void handleDuplicate_logsDuplicateAndSkips() {
        SkilloraEvent event = new SkilloraEvent(
                "evt-dup", "payment.succeeded", Instant.now(), "payment-service",
                Map.of("paymentId", 1L, "studentId", "u1"));
        when(eventLogService.isAlreadyReceived("evt-dup")).thenReturn(true);

        consumer.handleNotificationEvent(event);

        verify(notificationService, never()).createNotification(any(), any(), any(), any());
        verify(eventLogService).logEvent(eq("evt-dup"), eq("payment.succeeded"), eq("RECEIVED"), eq("DUPLICATE"), eq(event), any());
    }

    @Test
    void handlePaymentClassExamForumEvents_createFrenchNotifications() {
        when(eventLogService.isAlreadyReceived(any())).thenReturn(false);

        SkilloraEvent payment = new SkilloraEvent(
                "e1", "payment.succeeded", Instant.now(), "payment-service",
                Map.of("paymentId", 10L, "studentId", "stu-1", "amount", 120.0, "currency", "TND"));
        consumer.handleNotificationEvent(payment);
        verify(notificationService).createNotification(
                "stu-1", "payment.succeeded", "Votre paiement de 120 TND a été confirmé.", "10");

        SkilloraEvent enroll = new SkilloraEvent(
                "e2", "class.enrollment.activated", Instant.now(), "classe-service",
                Map.of("enrollmentId", 5L, "classId", 3L, "courseId", 9L, "studentId", "stu-1"));
        consumer.handleNotificationEvent(enroll);
        verify(notificationService).createNotification(
                "stu-1", "class.enrollment.activated", "Votre inscription à la classe 3 est active.", "3");

        SkilloraEvent exam = new SkilloraEvent(
                "e3", "exam.graded", Instant.now(), "examen-service",
                Map.of("examId", "ex-7", "studentId", "stu-1", "courseId", "9", "score", 16.0, "maxScore", 20.0, "passed", true));
        consumer.handleNotificationEvent(exam);
        verify(notificationService).createNotification(
                "stu-1", "exam.graded", "Votre note à l'examen ex-7 : 16/20.", "ex-7");

        SkilloraEvent forum = new SkilloraEvent(
                "e4", "forum.post.moderated", Instant.now(), "forum-service",
                Map.of("postId", "p-1", "authorId", "stu-1", "action", "LOCK"));
        consumer.handleNotificationEvent(forum);
        verify(notificationService).createNotification(
                "stu-1", "forum.post.moderated", "Votre publication a été modérée.", "p-1");
    }
}
