package com.elearning.user.service;

import com.elearning.user.dto.NotificationResponse;
import com.elearning.user.exception.ForbiddenOperationException;
import com.elearning.user.exception.ResourceNotFoundException;
import com.elearning.user.model.Notification;
import com.elearning.user.repository.NotificationRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public Notification createNotification(String userId, String type, String message, String reference) {
        Notification notification = Notification.builder()
                .userId(userId)
                .type(type)
                .message(message)
                .reference(reference)
                .read(false)
                .createdAt(Instant.now())
                .build();
        return notificationRepository.save(notification);
    }

    public List<NotificationResponse> getMyNotifications(String userId, boolean unreadOnly) {
        List<Notification> list = unreadOnly
                ? notificationRepository.findByUserIdAndReadFalseOrderByCreatedAtDesc(userId)
                : notificationRepository.findByUserIdOrderByCreatedAtDesc(userId);
        return list.stream().map(this::toResponse).toList();
    }

    public NotificationResponse markAsRead(String notificationId, String userId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification introuvable : " + notificationId));

        if (!notification.getUserId().equals(userId)) {
            throw new ForbiddenOperationException("Accès refusé : cette notification appartient à un autre utilisateur");
        }

        if (!notification.isRead()) {
            notification.setRead(true);
            notification = notificationRepository.save(notification);
        }
        return toResponse(notification);
    }

    private NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(
                n.getId(),
                n.getUserId(),
                n.getType(),
                n.getMessage(),
                n.getReference(),
                n.isRead(),
                n.getCreatedAt()
        );
    }
}
