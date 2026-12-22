package com.elearning.user.event;

import com.elearning.user.config.RabbitMQConfig;
import com.elearning.user.model.User;
import com.elearning.user.model.UserStatus;
import com.elearning.user.repository.OutboxEventRepository;
import com.elearning.user.repository.RoleRepository;
import com.elearning.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;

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
            if (user.getDeletionRequestId() == null) {
                continue;
            }
            Instant requestTime = user.getDeletionRequestedAt();
            if (requestTime == null) {
                requestTime = Instant.now();
            }
            String roleName = user.getRoleId() == null ? null
                    : roleRepository.findById(user.getRoleId()).map(role -> role.getName()).orElse(null);
            if (roleName == null) {
                continue;
            }
            boolean hasOutbox = !outboxEventRepository.findByResourceIdAndRoutingKey(
                    user.getDeletionRequestId(),
                    RabbitMQConfig.USER_DELETION_REQUESTED_ROUTING_KEY).isEmpty();
            if (!hasOutbox) {
                userEventPublisher.publishUserDeletionRequested(
                        user, roleName, user.getDeletionRequestId(), requestTime);
            }
        }
    }
}
