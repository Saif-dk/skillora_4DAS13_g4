package com.elearning.forum.event;

import com.elearning.forum.dto.CommentResponse;
import com.elearning.forum.dto.CreateCommentRequest;
import com.elearning.forum.model.Comment;
import com.elearning.forum.model.OutboxEvent;
import com.elearning.forum.model.OutboxStatus;
import com.elearning.forum.model.Post;
import com.elearning.forum.repository.CommentRepository;
import com.elearning.forum.repository.OutboxEventRepository;
import com.elearning.forum.repository.PostRepository;
import com.elearning.forum.security.AuthUser;
import com.elearning.forum.security.CorrelationIdFilter;
import com.elearning.forum.service.CommentService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.MDC;

import java.util.Optional;
import java.util.Set;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ForumEventPublisherTest {

    @Test
    void enqueuesCommentCreatedEnvelopeWithExactFieldsAndNoSecrets() throws Exception {
        OutboxEventRepository outboxRepo = mock(OutboxEventRepository.class);
        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        ForumEventOutbox outbox = new ForumEventOutbox(outboxRepo, mapper, true);
        ForumEventPublisher publisher = new ForumEventPublisher(outbox);

        Post post = Post.builder()
                .id("post-1")
                .authorId("user-author-1")
                .title("Question")
                .content("Help")
                .categoryId("cat-1")
                .build();

        Comment comment = Comment.builder()
                .id("comment-1")
                .postId("post-1")
                .authorId("user-commenter-2")
                .authorEmail("commenter@esprit.tn")
                .authorRole("STUDENT")
                .content("Here is the answer")
                .build();

        MDC.put(CorrelationIdFilter.MDC_KEY, "corr-forum-123");
        try {
            publisher.publishCommentCreated(comment, post);
        } finally {
            MDC.remove(CorrelationIdFilter.MDC_KEY);
        }

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepo).save(captor.capture());

        OutboxEvent saved = captor.getValue();
        assertThat(saved.getId()).isNotBlank();
        assertThat(saved.getEventType()).isEqualTo("CommentCreated");
        assertThat(saved.getRoutingKey()).isEqualTo("comment.created");
        assertThat(saved.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(saved.getCorrelationId()).isEqualTo("corr-forum-123");
        assertThat(saved.getAttempts()).isZero();

        JsonNode root = mapper.readTree(saved.getPayload());
        assertThat(root.get("eventId").asText()).isEqualTo(saved.getId());
        assertThat(root.get("eventType").asText()).isEqualTo("CommentCreated");
        assertThat(root.get("eventVersion").asInt()).isEqualTo(1);
        assertThat(root.get("producer").asText()).isEqualTo("skillora-forum-service");
        assertThat(root.get("correlationId").asText()).isEqualTo("corr-forum-123");
        assertThat(root.get("occurredAt").asText()).isNotBlank();

        JsonNode data = root.get("data");
        Set<String> dataFields = StreamSupport.stream(
                ((Iterable<String>) data::fieldNames).spliterator(), false)
                .collect(java.util.stream.Collectors.toSet());
        assertThat(dataFields).containsExactlyInAnyOrder("postId", "commentId", "postAuthorId", "commenterId");
        assertThat(data.get("postId").asText()).isEqualTo("post-1");
        assertThat(data.get("commentId").asText()).isEqualTo("comment-1");
        assertThat(data.get("postAuthorId").asText()).isEqualTo("user-author-1");
        assertThat(data.get("commenterId").asText()).isEqualTo("user-commenter-2");

        assertThat(saved.getPayload()).doesNotContain("commenter@esprit.tn");
        assertThat(saved.getPayload()).doesNotContain("Here is the answer");
    }

    @Test
    void doesNotWriteOutboxWhenEventsDisabled() {
        OutboxEventRepository outboxRepo = mock(OutboxEventRepository.class);
        ForumEventOutbox outbox = new ForumEventOutbox(outboxRepo, new ObjectMapper().findAndRegisterModules(), false);

        String eventId = outbox.enqueue(
                "CommentCreated",
                "comment.created",
                new CommentCreatedData("p1", "c1", "u1", "u2")
        );

        assertThat(eventId).isNull();
        verify(outboxRepo, never()).save(any());
    }

    @Test
    void createCommentPublishesCommentCreatedAfterSavingCommentAndPost() {
        CommentRepository commentRepo = mock(CommentRepository.class);
        PostRepository postRepo = mock(PostRepository.class);
        ForumEventPublisher publisher = mock(ForumEventPublisher.class);

        Post post = Post.builder()
                .id("post-42")
                .authorId("author-9")
                .commentCount(0)
                .locked(false)
                .build();

        when(postRepo.findById("post-42")).thenReturn(Optional.of(post));
        when(commentRepo.save(any(Comment.class))).thenAnswer(inv -> {
            Comment c = inv.getArgument(0);
            c.setId("comment-99");
            return c;
        });
        when(postRepo.save(any(Post.class))).thenAnswer(inv -> inv.getArgument(0));

        CommentService service = new CommentService(commentRepo, postRepo, publisher);
        AuthUser commenter = new AuthUser("commenter-7", "c@esprit.tn", "STUDENT");

        CommentResponse response = service.createComment("post-42", new CreateCommentRequest("Nice post!"), commenter);

        assertThat(response.id()).isEqualTo("comment-99");
        assertThat(post.getCommentCount()).isEqualTo(1);
        verify(publisher).publishCommentCreated(any(Comment.class), any(Post.class));
    }
}
