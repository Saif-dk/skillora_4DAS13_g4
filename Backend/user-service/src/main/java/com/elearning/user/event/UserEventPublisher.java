package com.elearning.user.event;

import com.elearning.user.config.RabbitMQConfig;
import com.elearning.user.model.User;
import org.springframework.stereotype.Component;
import com.elearning.user.event.UserDeletionRequestedData;
import java.time.Instant;

@Component
public class UserEventPublisher {

    private final UserEventOutbox outbox;

    public UserEventPublisher(UserEventOutbox outbox) {
        this.outbox = outbox;
    }

    public void publishUserRegistered(User user, String roleName) {
        UserRegisteredData data = new UserRegisteredData(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                roleName
        );
        outbox.enqueue("UserRegistered", RabbitMQConfig.USER_REGISTERED_ROUTING_KEY, data);
    }

    public void publishUserActivated(User user, String roleName) {
        outbox.enqueue(
                "UserActivated",
                RabbitMQConfig.USER_ACTIVATED_ROUTING_KEY,
                new UserLifecycleData(user.getId(), user.getEmail(), roleName)
        );
    }

    public void publishUserDeactivated(User user, String roleName) {
        outbox.enqueue(
                "UserDeactivated",
                RabbitMQConfig.USER_DEACTIVATED_ROUTING_KEY,
                new UserLifecycleData(user.getId(), user.getEmail(), roleName)
        );
    }

    public void publishUserDeleted(User user, String roleName) {
        outbox.enqueue(
                "UserDeleted",
                RabbitMQConfig.USER_DELETED_ROUTING_KEY,
                new UserLifecycleData(user.getId(), user.getEmail(), roleName)
        );
    }

    public String publishUserDeletionRequested(User user, String roleName,
                                               String deletionRequestId,
                                               Instant requestTime) {
        return outbox.enqueueRequired(
                "UserDeletionRequested",
                RabbitMQConfig.USER_DELETION_REQUESTED_ROUTING_KEY,
                new UserDeletionRequestedData(
                        user.getId(), roleName, deletionRequestId, requestTime),
                deletionRequestId);
    }
}
