package com.elearning.forum.service;

import com.elearning.forum.event.ForumEventOutbox;
import com.elearning.forum.event.UserDeletionRequestedEvent;
import com.elearning.forum.model.Comment;
import com.elearning.forum.model.Post;
import com.elearning.forum.model.ProcessedEvent;
import com.elearning.forum.repository.CommentRepository;
import com.elearning.forum.repository.PostRepository;
import com.elearning.forum.repository.ProcessedEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class UserDeletionLifecycleService {

    public static final String CONSUMER = "forum";

    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final ForumEventOutbox eventOutbox;

    public void handleDeletionRequested(UserDeletionRequestedEvent event) {
        validate(event);
        if (processedEventRepository.findByEventIdAndConsumer(event.eventId(), CONSUMER).isPresent()) {
            // The first attempt may have persisted the processed marker but failed to save
            // its completion outbox row. enqueueRequired deliberately retries that write.
            enqueueCompletion(event);
            return;
        }

        String userId = event.data().userId();
        for (Post post : postRepository.findAll()) {
            if (post.getLikedBy() != null) {
                post.getLikedBy().remove(userId);
            }
            if (userId.equals(post.getAuthorId())) {
                post.setAuthorId("DELETED_USER");
                post.setAuthorEmail("deleted@deleted.invalid");
                post.setAuthorRole("DELETED");
            }
            postRepository.save(post);
        }
        for (Comment comment : commentRepository.findAll()) {
            if (userId.equals(comment.getAuthorId())) {
                comment.setAuthorId("DELETED_USER");
                comment.setAuthorEmail("deleted@deleted.invalid");
                comment.setAuthorRole("DELETED");
                commentRepository.save(comment);
            }
        }

        processedEventRepository.save(ProcessedEvent.builder()
                .id(event.eventId() + ":" + CONSUMER)
                .eventId(event.eventId())
                .consumer(CONSUMER)
                .processedAt(Instant.now())
                .build());
        enqueueCompletion(event);
    }

    private void validate(UserDeletionRequestedEvent event) {
        if (event == null
                || event.eventId() == null || event.eventId().isBlank()
                || !"UserDeletionRequested".equals(event.eventType())
                || event.eventVersion() != 1
                || event.data() == null
                || event.data().userId() == null || event.data().userId().isBlank()
                || event.data().deletionRequestId() == null
                || event.data().deletionRequestId().isBlank()) {
            throw new IllegalArgumentException("Malformed UserDeletionRequested event");
        }
    }

    private void enqueueCompletion(UserDeletionRequestedEvent event) {
        eventOutbox.enqueueRequired(
                "UserDeletionCompleted",
                "user.deletion.completed",
                Map.of(
                        "userId", event.data().userId(),
                        "deletionRequestId", event.data().deletionRequestId(),
                        "serviceName", "forum"),
                event.correlationId());
    }
}
