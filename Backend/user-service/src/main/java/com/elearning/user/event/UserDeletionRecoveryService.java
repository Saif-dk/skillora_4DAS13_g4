package com.elearning.user.event;

import com.elearning.user.config.RabbitMQConfig;
import com.elearning.user.model.OutboxEvent;
import com.elearning.user.model.OutboxStatus;
import com.elearning.user.model.User;
import com.elearning.user.model.UserStatus;
import com.elearning.user.repository.OutboxEventRepository;
import com.elearning.user.repository.RoleRepository;
import com.elearning.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserDeletionRecoveryService {

    private final UserRepository userRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final UserEventPublisher userEventPublisher;
    private final RoleRepository roleRepository;

    @Scheduled(fixedDelayString = "${app.deletion.recovery-delay-ms:60000}")
    public void recoverPendingDeletionRequests() {
        for (User user : userRepository.findByStatus(UserStatus.DELETION_PENDING)) {
            if (user.getDeletionRequestId() == null || user.getDeletionRequestId().isBlank()) {
                continue;
            }

            Instant requestTime = user.getDeletionRequestedAt() == null
                    ? Instant.now()
                    : user.getDeletionRequestedAt();
            String roleName = user.getRoleId() == null
                    ? null
                    : roleRepository.findById(user.getRoleId()).map(role -> role.getName()).orElse(null);
            if (roleName == null) {
                continue;
            }

            List<OutboxEvent> existingEvents = outboxEventRepository.findByResourceIdAndRoutingKey(
                    user.getDeletionRequestId(),
                    RabbitMQConfig.USER_DELETION_REQUESTED_ROUTING_KEY);

            // PENDING or PUBLISHED means the original request is already durably queued/sent.
            // Do not create another message in those cases.
            boolean hasUsableEvent = existingEvents.stream()
                    .anyMatch(event -> event.getStatus() != OutboxStatus.FAILED);
            if (hasUsableEvent) {
                continue;
            }

            // The publisher gives up by marking an event FAILED after max attempts. The old
            // implementation treated that row as proof that the request had been queued,
            // leaving the user DELETION_PENDING forever. Re-arm the same durable event instead.
            OutboxEvent failedEvent = existingEvents.stream()
                    .filter(event -> event.getStatus() == OutboxStatus.FAILED)
                    .findFirst()
                    .orElse(null);
            if (failedEvent != null) {
                failedEvent.setStatus(OutboxStatus.PENDING);
                failedEvent.setAttempts(0);
                failedEvent.setNextAttemptAt(Instant.now());
                failedEvent.setLockedUntil(null);
                failedEvent.setLastError(null);
                outboxEventRepository.save(failedEvent);
                continue;
            }

            userEventPublisher.publishUserDeletionRequested(
                    user, roleName, user.getDeletionRequestId(), requestTime);
        }
    }
}
