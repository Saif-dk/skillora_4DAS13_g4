
package com.elearning.user.event;

import com.elearning.user.model.ProcessedEvent;
import com.elearning.user.model.User;
import com.elearning.user.model.UserStatus;
import com.elearning.user.repository.ProcessedEventRepository;
import com.elearning.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserDeletionCompletionService {

    public static final String CONSUMER = "user-service";

    public static final Set<String> REQUIRED_SERVICES = Set.of(
            "assessment",
            "classroom",
            "course",
            "payment",
            "forum",
            "complaint"
    );

    private final UserRepository userRepository;
    private final ProcessedEventRepository processedEventRepository;

    public void handleCompletion(UserDeletionCompletedEvent event) {

        // 1. Validate the incoming event
        if (event == null
                || event.eventId() == null || event.eventId().isBlank()
                || !"UserDeletionCompleted".equals(event.eventType())
                || event.eventVersion() != 1
                || event.data() == null
                || event.data().userId() == null || event.data().userId().isBlank()
                || event.data().deletionRequestId() == null
                || event.data().deletionRequestId().isBlank()
                || event.data().serviceName() == null
                || event.data().serviceName().isBlank()) {

            throw new IllegalArgumentException(
                    "Malformed UserDeletionCompleted event"
            );
        }

        String serviceName = event.data().serviceName().toLowerCase();
        String processedEventId = event.eventId() + ":" + CONSUMER;

        // 2. Ignore events that have already been processed.
        // This check must happen before looking up the user because
        // the user may already have been physically deleted.
        if (processedEventRepository.existsById(processedEventId)) {
            return;
        }

        if (!REQUIRED_SERVICES.contains(serviceName)) {
            throw new IllegalArgumentException(
                    "Unknown service completion: " + serviceName
            );
        }

        // 3. Find the user whose deletion is pending
        User user = userRepository.findById(event.data().userId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "User not found for deletion completion"
                ));

        // 4. Verify that the completion belongs to the current request
        if (user.getStatus() != UserStatus.DELETION_PENDING
                || !event.data().deletionRequestId()
                .equals(user.getDeletionRequestId())) {

            throw new IllegalArgumentException(
                    "Completion does not match the pending deletion request"
            );
        }

        // 5. Register this event as processed
        try {
            processedEventRepository.save(
                    ProcessedEvent.builder()
                            .id(processedEventId)
                            .eventId(event.eventId())
                            .eventType(event.eventType())
                            .consumer(CONSUMER)
                            .status("RECEIVED")
                            .processedAt(Instant.now())
                            .build()
            );
        } catch (DuplicateKeyException ignored) {
            // Another delivery already registered this event.
            return;
        }

        // 6. Record the service completion
        Set<String> completed = user.getDeletionCompletedServices();

        if (completed == null) {
            completed = new java.util.HashSet<>();
            user.setDeletionCompletedServices(completed);
        }

        completed.add(serviceName);

        // 7. Check whether all six services have completed deletion
        if (completed.containsAll(REQUIRED_SERVICES)) {

            // 8. Physically delete the user from MongoDB
            userRepository.delete(user);

        } else {

            // 9. Save progress while waiting for remaining services
            userRepository.save(user);
        }
    }
}