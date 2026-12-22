package tn.esprit.examen.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RabbitMQConfigTest {

    @Test
    void courseAndUserDeletionQueuesAreDurableAndBound() {
        RabbitMQConfig config = new RabbitMQConfig();
        TopicExchange exchange = config.skilloraExchange();
        Queue courseQueue = config.courseUnpublishedQueue();
        Queue userQueue = config.userDeletionRequestedQueue();
        Binding courseBinding = config.courseUnpublishedBinding(courseQueue, exchange);
        Binding userBinding = config.userDeletionRequestedBinding(userQueue, exchange);

        assertTrue(courseQueue.isDurable());
        assertTrue(userQueue.isDurable());
        assertEquals("course.unpublished", courseBinding.getRoutingKey());
        assertEquals("user.deletion_requested", userBinding.getRoutingKey());
        assertEquals(RabbitMQConfig.COURSE_UNPUBLISHED_DLQ,
                courseQueue.getArguments().get("x-dead-letter-routing-key"));
    }
}
