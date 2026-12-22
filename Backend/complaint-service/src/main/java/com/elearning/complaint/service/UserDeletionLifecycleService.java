package com.elearning.complaint.service;

import com.elearning.complaint.dto.UserDeletionRequestedEvent;
import com.elearning.complaint.entity.ProcessedEvent;
import com.elearning.complaint.repository.ComplaintReplyRepository;
import com.elearning.complaint.repository.ComplaintRepository;
import com.elearning.complaint.repository.ProcessedEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;

@Service
public class UserDeletionLifecycleService {

    public static final String CONSUMER = "complaint";
    public static final String ANON_USER_ID = "DELETED_USER";
    public static final String ANON_ROLE = "DELETED";

    private static final Set<String> SUPPORTED_ROLES = Set.of("STUDENT", "TEACHER");

    private final ComplaintRepository complaintRepository;
    private final ComplaintReplyRepository replyRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final DeletionEventOutbox deletionEventOutbox;

    public UserDeletionLifecycleService(
            ComplaintRepository complaintRepository,
            ComplaintReplyRepository replyRepository,
            ProcessedEventRepository processedEventRepository,
            DeletionEventOutbox deletionEventOutbox) {
        this.complaintRepository = complaintRepository;
        this.replyRepository = replyRepository;
        this.processedEventRepository = processedEventRepository;
        this.deletionEventOutbox = deletionEventOutbox;
    }

    @Transactional
    public void handleDeletionRequested(UserDeletionRequestedEvent event) {
        validate(event);

        // The outbox row and processed marker are committed in the same transaction.
        // On redelivery, the original completion event is already durably queued/published.
        if (processedEventRepository.existsByEventIdAndConsumer(event.eventId(), CONSUMER)) {
            return;
        }

        String userId = event.data().userId();
        complaintRepository.anonymizeRequester(userId, ANON_USER_ID);
        replyRepository.anonymizeSender(userId, ANON_USER_ID, ANON_ROLE);

        ProcessedEvent processed = new ProcessedEvent();
        processed.setEventId(event.eventId());
        processed.setConsumer(CONSUMER);
        processed.setProcessedAt(Instant.now());
        processedEventRepository.save(processed);

        // If this fails, the whole transaction rolls back, allowing RabbitMQ retry.
        deletionEventOutbox.enqueueCompletion(event);
    }

    private void validate(UserDeletionRequestedEvent event) {
        if (event == null
                || event.eventId() == null || event.eventId().isBlank()
                || !"UserDeletionRequested".equals(event.eventType())
                || event.eventVersion() != 1
                || event.data() == null
                || event.data().userId() == null || event.data().userId().isBlank()
                || event.data().deletionRequestId() == null || event.data().deletionRequestId().isBlank()
                || event.data().role() == null || event.data().role().isBlank()) {
            throw new IllegalArgumentException("Malformed UserDeletionRequested event");
        }

        String role = event.data().role().trim().toUpperCase();
        if (!SUPPORTED_ROLES.contains(role)) {
            throw new IllegalArgumentException("Unsupported role in user deletion event: " + role);
        }
    }
}
