package tn.esprit.examen.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // Même exchange que course-service et payment-service (durable, non auto-delete)
    public static final String EXCHANGE = "skillora.events";
    public static final String DLX = "skillora.dlx";
    public static final String EXAMEN_PUBLIE_ROUTING_KEY = "exam.published";
    public static final String COURSE_UNPUBLISHED_QUEUE = "assessment.course.unpublished";
    public static final String COURSE_UNPUBLISHED_DLQ = COURSE_UNPUBLISHED_QUEUE + ".dlq";
    public static final String COURSE_UNPUBLISHED_ROUTING_KEY = "course.unpublished";
    public static final String USER_DELETION_REQUESTED_QUEUE = "assessment.user.deletion_requested";
    public static final String USER_DELETION_REQUESTED_DLQ = USER_DELETION_REQUESTED_QUEUE + ".dlq";
    public static final String USER_DELETION_REQUESTED_ROUTING_KEY = "user.deletion_requested";

    @Bean
    public TopicExchange skilloraExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange skilloraDlx() {
        return new TopicExchange(DLX, true, false);
    }

    @Bean
    public Queue courseUnpublishedQueue() {
        return QueueBuilder.durable(COURSE_UNPUBLISHED_QUEUE)
                .deadLetterExchange(DLX)
                .deadLetterRoutingKey(COURSE_UNPUBLISHED_DLQ)
                .build();
    }

    @Bean
    public Queue courseUnpublishedDlq() {
        return QueueBuilder.durable(COURSE_UNPUBLISHED_DLQ).build();
    }

    @Bean
    public Binding courseUnpublishedBinding(Queue courseUnpublishedQueue, TopicExchange skilloraExchange) {
        return BindingBuilder.bind(courseUnpublishedQueue)
                .to(skilloraExchange)
                .with(COURSE_UNPUBLISHED_ROUTING_KEY);
    }

    @Bean
    public Binding courseUnpublishedDlqBinding(Queue courseUnpublishedDlq,
                                               TopicExchange skilloraDlx) {
        return BindingBuilder.bind(courseUnpublishedDlq)
                .to(skilloraDlx)
                .with(COURSE_UNPUBLISHED_DLQ);
    }

    @Bean
    public Queue userDeletionRequestedQueue() {
        return QueueBuilder.durable(USER_DELETION_REQUESTED_QUEUE)
                .deadLetterExchange(DLX)
                .deadLetterRoutingKey(USER_DELETION_REQUESTED_DLQ)
                .build();
    }

    @Bean
    public Queue userDeletionRequestedDlq() {
        return QueueBuilder.durable(USER_DELETION_REQUESTED_DLQ).build();
    }

    @Bean
    public Binding userDeletionRequestedBinding(Queue userDeletionRequestedQueue,
                                               TopicExchange skilloraExchange) {
        return BindingBuilder.bind(userDeletionRequestedQueue)
                .to(skilloraExchange)
                .with(USER_DELETION_REQUESTED_ROUTING_KEY);
    }

    @Bean
    public Binding userDeletionRequestedDlqBinding(Queue userDeletionRequestedDlq,
                                                   TopicExchange skilloraDlx) {
        return BindingBuilder.bind(userDeletionRequestedDlq)
                .to(skilloraDlx)
                .with(USER_DELETION_REQUESTED_DLQ);
    }

    // Les événements sont envoyés en JSON (et non en sérialisation Java)
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory, MessageConverter jsonMessageConverter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jsonMessageConverter);
        factory.setDefaultRequeueRejected(false);
        factory.setAdviceChain(RetryInterceptorBuilder.stateless()
                .maxAttempts(5)
                .backOffOptions(500, 2.0, 10000)
                .recoverer(new RejectAndDontRequeueRecoverer())
                .build());
        return factory;
    }
}