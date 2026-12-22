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
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserDeletionCompletionService {

    public static final String CONSUMER = "user-service";
    public static final Set<String> REQUIRED_SERVICES = Set.of(
            "assessment", "classroom", "course", "payment", "forum", "complaint");

    private final UserRepository userRepository;
    private final ProcessedEventRepository processedEventRepository;

    public void handleCompletion(UserDeletionCompletedEvent event) {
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
            throw new IllegalArgumentException("Malformed UserDeletionCompleted event");
        }
        String serviceName = event.data().serviceName().toLowerCase();
        if (!REQUIRED_SERVICES.contains(serviceName)) {
            throw new IllegalArgumentException("Unknown service completion");
        }

        User user = userRepository.findById(event.data().userId()).orElse(null);
        if (user == null
                || user.getStatus() != UserStatus.DELETION_PENDING
                || !event.data().deletionRequestId().equals(user.getDeletionRequestId())) {
            throw new IllegalArgumentException("Completion does not match the pending deletion request");
        }

        try {
            processedEventRepository.save(ProcessedEvent.builder()
                    .id(event.eventId() + ":" + CONSUMER)
                    .eventId(event.eventId())
                    .eventType(event.eventType())
                    .consumer(CONSUMER)
                    .status("RECEIVED")
                    .processedAt(Instant.now())
                    .build());
        } catch (DuplicateKeyException ignored) {
            return;
        }

        Set<String> completed = user.getDeletionCompletedServices();
        if (completed == null) {
            completed = new java.util.HashSet<>();
            user.setDeletionCompletedServices(completed);
        }
        completed.add(serviceName);

        if (REQUIRED_SERVICES.equals(completed)) {
            finalizeTombstone(user);
        }
        userRepository.save(user);
    }

    private void finalizeTombstone(User user) {
        Instant now = Instant.now();
        user.setStatus(UserStatus.INACTIVE);
        user.setDeletionFinalizedAt(now);
        user.setFirstName("Deleted");
        user.setLastName("User");
        user.setEmail("deleted-" + user.getId() + "@deleted.invalid");
        user.setPasswordHash(null);
        user.setRoleId(null);
        user.setUpdatedAt(now);
    }
}
