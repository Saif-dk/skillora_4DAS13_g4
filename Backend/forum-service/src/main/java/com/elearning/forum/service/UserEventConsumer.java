package com.elearning.forum.service;

import com.elearning.forum.config.RabbitConfig;
import com.elearning.forum.event.SkilloraEvent;
import com.elearning.forum.event.UserLifecyclePayload;
import com.elearning.forum.model.BlockedUser;
import com.elearning.forum.model.Post;
import com.elearning.forum.repository.BlockedUserRepository;
import com.elearning.forum.repository.PostRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class UserEventConsumer {

    private final BlockedUserRepository blockedUserRepository;
    private final PostRepository postRepository;
    private final EventLogService eventLogService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitConfig.QUEUE_NAME)
    public void handleEvent(SkilloraEvent event) {
        if (event == null || event.eventId() == null || event.eventType() == null) {
            log.warn("Événement Skillora invalide ignoré dans forum-service");
            return;
        }

        if (eventLogService.isAlreadyReceived(event.eventId())) {
            log.info("Événement dupliqué ignoré eventId={} type={}", event.eventId(), event.eventType());
            eventLogService.record(
                    event.eventId(),
                    event.eventType(),
                    EventLogService.DIRECTION_RECEIVED,
                    EventLogService.STATUS_DUPLICATE,
                    event,
                    event.occurredAt()
            );
            return;
        }

        String type = event.eventType();
        if ("user.deactivated".equals(type) || "user.deleted".equals(type)) {
            UserLifecyclePayload payload = objectMapper.convertValue(event.payload(), UserLifecyclePayload.class);
            if (payload != null && payload.userId() != null && !payload.userId().isBlank()) {
                if (!blockedUserRepository.existsById(payload.userId())) {
                    blockedUserRepository.save(new BlockedUser(payload.userId(), type, Instant.now()));
                }
                List<Post> posts = postRepository.findByAuthorId(payload.userId());
                if (!posts.isEmpty()) {
                    posts.forEach(post -> post.setHidden(true));
                    postRepository.saveAll(posts);
                    log.info("{} posts masqués pour userId={} ({})", posts.size(), payload.userId(), type);
                }
                log.info("Utilisateur bloqué dans forum-service userId={} reason={}", payload.userId(), type);
            }
        } else if ("user.activated".equals(type)) {
            UserLifecyclePayload payload = objectMapper.convertValue(event.payload(), UserLifecyclePayload.class);
            if (payload != null && payload.userId() != null && !payload.userId().isBlank()) {
                blockedUserRepository.deleteById(payload.userId());
                List<Post> posts = postRepository.findByAuthorId(payload.userId());
                if (!posts.isEmpty()) {
                    posts.forEach(post -> post.setHidden(false));
                    postRepository.saveAll(posts);
                    log.info("{} posts réaffichés pour userId={}", posts.size(), payload.userId());
                }
                log.info("Utilisateur débloqué dans forum-service userId={}", payload.userId());
            }
        } else {
            log.debug("Événement ignoré dans forum-service eventType={}", type);
        }

        eventLogService.record(
                event.eventId(),
                type,
                EventLogService.DIRECTION_RECEIVED,
                EventLogService.STATUS_OK,
                event,
                event.occurredAt()
        );
    }
}
