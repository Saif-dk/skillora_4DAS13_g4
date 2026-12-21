package com.elearning.forum.event;

import com.elearning.forum.config.RabbitMQConfig;
import com.elearning.forum.model.OutboxEvent;
import com.elearning.forum.model.OutboxStatus;
import com.elearning.forum.repository.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OutboxPublisherTest {

    @Test
    void publishesRawUtf8JsonWithHeadersAndMarksPublishedOnAck() {
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);
        OutboxEventRepository outboxRepo = mock(OutboxEventRepository.class);
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);

        OutboxEvent event = OutboxEvent.builder()
                .id("evt-1")
                .eventType("CommentCreated")
                .routingKey("comment.created")
                .payload("{\"eventId\":\"evt-1\",\"eventType\":\"CommentCreated\"}")
                .correlationId("corr-1")
                .status(OutboxStatus.PENDING)
                .createdAt(Instant.now())
                .nextAttemptAt(Instant.now())
                .attempts(0)
                .build();

        when(mongoTemplate.findAndModify(any(Query.class), any(Update.class),
                any(FindAndModifyOptions.class), eq(OutboxEvent.class)))
                .thenReturn(event)
                .thenReturn(null);
        when(outboxRepo.findFirstByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(Optional.empty());

        doAnswer(inv -> {
            CorrelationData cd = inv.getArgument(3);
            cd.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).send(
                eq(RabbitMQConfig.SKILLORA_EXCHANGE),
                eq("comment.created"),
                any(Message.class),
                any(CorrelationData.class));

        OutboxPublisher publisher = new OutboxPublisher(mongoTemplate, outboxRepo, rabbitTemplate, 25, 10, 2000, 180);
        publisher.publishDueEvents();

        ArgumentCaptor<Message> msgCaptor = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate).send(eq(RabbitMQConfig.SKILLORA_EXCHANGE), eq("comment.created"),
                msgCaptor.capture(), any(CorrelationData.class));

        Message sent = msgCaptor.getValue();
        assertThat(new String(sent.getBody(), StandardCharsets.UTF_8)).isEqualTo(event.getPayload());
        assertThat(sent.getMessageProperties().getContentType()).isEqualTo("application/json");
        assertThat(sent.getMessageProperties().getDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);
        assertThat(sent.getMessageProperties().getMessageId()).isEqualTo("evt-1");
        assertThat(sent.getMessageProperties().getCorrelationId()).isEqualTo("corr-1");
        assertThat((String) sent.getMessageProperties().getHeader("eventType")).isEqualTo("CommentCreated");
        assertThat((Integer) sent.getMessageProperties().getHeader("eventVersion")).isEqualTo(1);

        ArgumentCaptor<Update> updateCaptor = ArgumentCaptor.forClass(Update.class);
        verify(mongoTemplate).updateFirst(any(Query.class), updateCaptor.capture(), eq(OutboxEvent.class));
        assertThat(updateCaptor.getValue().getUpdateObject().get("$set").toString()).contains("PUBLISHED");
    }

    @Test
    void marksFailedAfterMaxAttemptsOnNackOrNullConfirm() {
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);
        OutboxEventRepository outboxRepo = mock(OutboxEventRepository.class);
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);

        OutboxEvent event = OutboxEvent.builder()
                .id("evt-fail")
                .eventType("CommentCreated")
                .routingKey("comment.created")
                .payload("{\"eventId\":\"evt-fail\"}")
                .correlationId("corr-2")
                .status(OutboxStatus.PENDING)
                .createdAt(Instant.now())
                .nextAttemptAt(Instant.now())
                .attempts(9)
                .build();

        when(mongoTemplate.findAndModify(any(Query.class), any(Update.class),
                any(FindAndModifyOptions.class), eq(OutboxEvent.class)))
                .thenReturn(event)
                .thenReturn(null);
        when(outboxRepo.findFirstByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(Optional.empty());

        doAnswer(inv -> {
            CorrelationData cd = inv.getArgument(3);
            cd.getFuture().complete(null);
            return null;
        }).when(rabbitTemplate).send(
                eq(RabbitMQConfig.SKILLORA_EXCHANGE),
                eq("comment.created"),
                any(Message.class),
                any(CorrelationData.class));

        OutboxPublisher publisher = new OutboxPublisher(mongoTemplate, outboxRepo, rabbitTemplate, 25, 10, 2000, 180);
        publisher.publishDueEvents();

        ArgumentCaptor<Update> updateCaptor = ArgumentCaptor.forClass(Update.class);
        verify(mongoTemplate).updateFirst(any(Query.class), updateCaptor.capture(), eq(OutboxEvent.class));
        String setDoc = updateCaptor.getValue().getUpdateObject().get("$set").toString();
        assertThat(setDoc).contains("FAILED");
        assertThat(setDoc).contains("attempts=10");
    }
}
