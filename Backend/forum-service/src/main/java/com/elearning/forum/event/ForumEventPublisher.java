package com.elearning.forum.event;

import com.elearning.forum.config.RabbitMQConfig;
import com.elearning.forum.model.Comment;
import com.elearning.forum.model.Post;
import org.springframework.stereotype.Component;

@Component
public class ForumEventPublisher {

    public static final String EVENT_COMMENT_CREATED = "CommentCreated";

    private final ForumEventOutbox outbox;

    public ForumEventPublisher(ForumEventOutbox outbox) {
        this.outbox = outbox;
    }

    public void publishCommentCreated(Comment comment, Post post) {
        CommentCreatedData data = new CommentCreatedData(
                post.getId(),
                comment.getId(),
                post.getAuthorId(),
                comment.getAuthorId()
        );
        outbox.enqueue(EVENT_COMMENT_CREATED, RabbitMQConfig.COMMENT_CREATED_ROUTING_KEY, data);
    }
}
