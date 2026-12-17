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
class ComplaintEventConsumerTest {

    @Mock
    private NotificationService notificationService;

    @Mock
    private EventLogService eventLogService;

    private ComplaintEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new ComplaintEventConsumer(notificationService, eventLogService, new ObjectMapper());
    }

    @Test
    void handleComplaintEvent_logsDuplicateAndSkipsNotification_whenEventIdAlreadyReceived() {
        SkilloraEvent event = new SkilloraEvent(
                "evt-10",
                "complaint.status.changed",
                Instant.now(),
                "complaint-service",
                Map.of("complaintId", "c1", "reference", "REC-1234ABCD", "studentId", "u1",
                        "oldStatus", "OPEN", "newStatus", "ACCEPTED", "changedByAdminId", "admin1")
        );
        when(eventLogService.isAlreadyReceived("evt-10")).thenReturn(true);

        consumer.handleComplaintEvent(event);

        verify(notificationService, never()).createNotification(any(), any(), any(), any());
        verify(eventLogService).logEvent(
                eq("evt-10"), eq("complaint.status.changed"), eq("RECEIVED"), eq("DUPLICATE"), eq(event), eq(event.occurredAt()));
    }

    @Test
    void handleComplaintEvent_createsNotification_onComplaintStatusChanged() {
        SkilloraEvent event = new SkilloraEvent(
                "evt-11",
                "complaint.status.changed",
                Instant.now(),
                "complaint-service",
                Map.of("complaintId", "c1", "reference", "REC-1234ABCD", "studentId", "u1",
                        "oldStatus", "OPEN", "newStatus", "ACCEPTED", "changedByAdminId", "admin1")
        );
        when(eventLogService.isAlreadyReceived("evt-11")).thenReturn(false);

        consumer.handleComplaintEvent(event);

        verify(notificationService).createNotification(
                "u1",
                "complaint.status.changed",
                "Votre réclamation REC-1234ABCD est passée au statut ACCEPTED.",
                "REC-1234ABCD"
        );
        verify(eventLogService).logEvent(
                eq("evt-11"), eq("complaint.status.changed"), eq("RECEIVED"), eq("OK"), eq(event), eq(event.occurredAt()));
    }

    @Test
    void handleComplaintEvent_createsNotificationOnlyForAdminReply() {
        SkilloraEvent studentReply = new SkilloraEvent(
                "evt-12",
                "complaint.reply.added",
                Instant.now(),
                "complaint-service",
                Map.of("complaintId", "c1", "reference", "REC-1234ABCD", "studentId", "u1",
                        "replyAuthorId", "u1", "replyAuthorRole", "STUDENT")
        );
        when(eventLogService.isAlreadyReceived("evt-12")).thenReturn(false);

        consumer.handleComplaintEvent(studentReply);

        verify(notificationService, never()).createNotification(any(), any(), any(), any());
        verify(eventLogService).logEvent(
                eq("evt-12"), eq("complaint.reply.added"), eq("RECEIVED"), eq("OK"), eq(studentReply), eq(studentReply.occurredAt()));
    }
}
