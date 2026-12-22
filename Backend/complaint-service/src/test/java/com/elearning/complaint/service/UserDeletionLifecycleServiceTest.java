package com.elearning.complaint.service;

import com.elearning.complaint.dto.UserDeletionRequestedEvent;
import com.elearning.complaint.entity.ProcessedEvent;
import com.elearning.complaint.repository.ComplaintReplyRepository;
import com.elearning.complaint.repository.ComplaintRepository;
import com.elearning.complaint.repository.ProcessedEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserDeletionLifecycleServiceTest {

    @Mock
    private ComplaintRepository complaintRepository;

    @Mock
    private ComplaintReplyRepository replyRepository;

    @Mock
    private ProcessedEventRepository processedEventRepository;

    @Mock
    private DeletionEventOutbox deletionEventOutbox;

    @InjectMocks
    private UserDeletionLifecycleService lifecycleService;

    @Test
    void anonymizesComplaintRequestersAndReplySendersThenQueuesCompletion() {
        UserDeletionRequestedEvent event = event("STUDENT");
        when(processedEventRepository.existsByEventIdAndConsumer("evt-123", "complaint"))
                .thenReturn(false);

        lifecycleService.handleDeletionRequested(event);

        verify(complaintRepository).anonymizeRequester("user-123", "DELETED_USER");
        verify(replyRepository).anonymizeSender("user-123", "DELETED_USER", "DELETED");
        verify(processedEventRepository).save(any(ProcessedEvent.class));
        verify(deletionEventOutbox).enqueueCompletion(event);
    }

    @Test
    void duplicateEventDoesNotRepeatAnonymization() {
        UserDeletionRequestedEvent event = event("STUDENT");
        when(processedEventRepository.existsByEventIdAndConsumer("evt-123", "complaint"))
                .thenReturn(true);

        lifecycleService.handleDeletionRequested(event);

        verify(complaintRepository, never()).anonymizeRequester("user-123", "DELETED_USER");
        verify(replyRepository, never()).anonymizeSender("user-123", "DELETED_USER", "DELETED");
        verify(processedEventRepository, never()).save(any(ProcessedEvent.class));
        verify(deletionEventOutbox, never()).enqueueCompletion(event);
    }

    @Test
    void rejectsAdminDeletionEvents() {
        UserDeletionRequestedEvent event = event("ADMIN");
        assertThrows(IllegalArgumentException.class,
                () -> lifecycleService.handleDeletionRequested(event));
    }

    private UserDeletionRequestedEvent event(String role) {
        return new UserDeletionRequestedEvent(
                "evt-123",
                "UserDeletionRequested",
                1,
                Instant.parse("2026-12-22T19:00:00Z"),
                "skillora-user-service",
                "corr-123",
                new UserDeletionRequestedEvent.Data(
                        "user-123", role, "delete-request-123", Instant.parse("2026-12-22T19:00:00Z")));
    }
}
