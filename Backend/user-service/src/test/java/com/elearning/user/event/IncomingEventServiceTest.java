package com.elearning.user.event;

import com.elearning.user.model.Notification;
import com.elearning.user.model.ProcessedEvent;
import com.elearning.user.repository.NotificationRepository;
import com.elearning.user.repository.ProcessedEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.dao.DuplicateKeyException;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IncomingEventServiceTest {

    @Test
    void createsNotificationForPaymentSucceeded() {
        ProcessedEventRepository processedRepo = mock(ProcessedEventRepository.class);
        NotificationRepository notifRepo = mock(NotificationRepository.class);
        IncomingEventService service = new IncomingEventService(new ObjectMapper(), processedRepo, notifRepo);

        String json = """
                {
                  "eventId": "evt-100",
                  "eventType": "PaymentSucceeded",
                  "eventVersion": 1,
                  "data": { "studentId": "stu-42", "amount": 49.99, "currency": "EUR" }
                }
                """;
        service.handleMessage(jsonMessage(json));

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notifRepo).save(captor.capture());
        assertThat(captor.getValue().getRecipientUserId()).isEqualTo("stu-42");
        assertThat(captor.getValue().getType()).isEqualTo("PaymentSucceeded");
        assertThat(captor.getValue().getEventId()).isEqualTo("evt-100");
        assertThat(captor.getValue().isRead()).isFalse();
    }

    @Test
    void ignoresDuplicateEventWithoutCreatingNotification() {
        ProcessedEventRepository processedRepo = mock(ProcessedEventRepository.class);
        NotificationRepository notifRepo = mock(NotificationRepository.class);
        IncomingEventService service = new IncomingEventService(new ObjectMapper(), processedRepo, notifRepo);

        when(processedRepo.save(any(ProcessedEvent.class))).thenThrow(new DuplicateKeyException("dup"));

        String json = "{\"eventId\":\"evt-dup\",\"eventType\":\"PaymentSucceeded\",\"data\":{\"studentId\":\"stu-1\"}}";
        service.handleMessage(jsonMessage(json));

        verify(notifRepo, never()).save(any());
        verify(processedRepo, never()).deleteByEventIdAndConsumer(any(), any());
    }

    @Test
    void marksIgnoredWhenRecipientCannotBeIdentified() {
        ProcessedEventRepository processedRepo = mock(ProcessedEventRepository.class);
        NotificationRepository notifRepo = mock(NotificationRepository.class);
        IncomingEventService service = new IncomingEventService(new ObjectMapper(), processedRepo, notifRepo);

        String json = "{\"eventId\":\"evt-exam\",\"eventType\":\"ExamSubmitted\",\"data\":{}}";
        service.handleMessage(jsonMessage(json));

        verify(notifRepo, never()).save(any());
        ArgumentCaptor<ProcessedEvent> captor = ArgumentCaptor.forClass(ProcessedEvent.class);
        verify(processedRepo, times(2)).save(captor.capture());
        assertThat(captor.getAllValues().get(1).getStatus()).isEqualTo("IGNORED");
    }

    @Test
    void rejectsInvalidEnvelopeImmediatelyWithoutRetry() {
        ProcessedEventRepository processedRepo = mock(ProcessedEventRepository.class);
        NotificationRepository notifRepo = mock(NotificationRepository.class);
        IncomingEventService service = new IncomingEventService(new ObjectMapper(), processedRepo, notifRepo);

        assertThatThrownBy(() -> service.handleMessage(jsonMessage("{\"eventType\":\"PaymentSucceeded\"}")))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThatThrownBy(() -> service.handleMessage(jsonMessage("not-json")))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);

        verify(processedRepo, never()).save(any());
        verify(notifRepo, never()).save(any());
    }

    @Test
    void compensatesProcessedEventWhenNotificationSaveFails() {
        ProcessedEventRepository processedRepo = mock(ProcessedEventRepository.class);
        NotificationRepository notifRepo = mock(NotificationRepository.class);
        IncomingEventService service = new IncomingEventService(new ObjectMapper(), processedRepo, notifRepo);

        when(notifRepo.save(any(Notification.class))).thenThrow(new RuntimeException("Mongo write error"));

        String json = "{\"eventId\":\"evt-err\",\"eventType\":\"PaymentFailed\",\"data\":{\"studentId\":\"stu-9\"}}";
        assertThatThrownBy(() -> service.handleMessage(jsonMessage(json)))
                .isInstanceOf(RuntimeException.class);

        verify(processedRepo).deleteByEventIdAndConsumer("evt-err", IncomingEventService.CONSUMER);
    }

    private static Message jsonMessage(String body) {
        return new Message(body.getBytes(StandardCharsets.UTF_8), new MessageProperties());
    }
}
