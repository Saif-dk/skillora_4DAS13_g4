package com.elearning.complaint.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    private static final Logger log = LoggerFactory.getLogger(RabbitMQConfig.class);

    public static final String EXCHANGE = "skillora.events";
    public static final String DLX = "skillora.dlx";

    public static final String USER_DELETION_REQUESTED_ROUTING_KEY = "user.deletion_requested";
    public static final String USER_DELETION_COMPLETED_ROUTING_KEY = "user.deletion.completed";

    public static final String USER_DELETION_QUEUE = "complaint.user.deletion_requested";
    public static final String USER_DELETION_DLQ = USER_DELETION_QUEUE + ".dlq";

    @Bean
    public TopicExchange skilloraEventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange skilloraDeadLetterExchange() {
        return new TopicExchange(DLX, true, false);
    }

    @Bean
    public Queue userDeletionRequestedQueue() {
        return QueueBuilder.durable(USER_DELETION_QUEUE)
                .deadLetterExchange(DLX)
                .deadLetterRoutingKey(USER_DELETION_DLQ)
                .build();
    }

    @Bean
    public Queue userDeletionRequestedDlq() {
        return QueueBuilder.durable(USER_DELETION_DLQ).build();
    }

    @Bean
    public Binding userDeletionRequestedBinding(
            Queue userDeletionRequestedQueue,
            TopicExchange skilloraEventsExchange) {
        return BindingBuilder.bind(userDeletionRequestedQueue)
                .to(skilloraEventsExchange)
                .with(USER_DELETION_REQUESTED_ROUTING_KEY);
    }

    @Bean
    public Binding userDeletionRequestedDlqBinding(
            Queue userDeletionRequestedDlq,
            TopicExchange skilloraDeadLetterExchange) {
        return BindingBuilder.bind(userDeletionRequestedDlq)
                .to(skilloraDeadLetterExchange)
                .with(USER_DELETION_DLQ);
    }

    @Bean
    public MessageConverter complaintJacksonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    @Bean
    public RabbitTemplate rabbitTemplate(
            ConnectionFactory connectionFactory,
            MessageConverter complaintJacksonMessageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(complaintJacksonMessageConverter);
        template.setMandatory(true);
        template.setReturnsCallback(returned -> log.error(
                "Unrouted RabbitMQ message: exchange={} routingKey={} replyCode={} replyText={} messageId={}",
                returned.getExchange(), returned.getRoutingKey(), returned.getReplyCode(),
                returned.getReplyText(), returned.getMessage().getMessageProperties().getMessageId()));
        return template;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            MessageConverter complaintJacksonMessageConverter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(complaintJacksonMessageConverter);
        factory.setDefaultRequeueRejected(false);
        factory.setAdviceChain(RetryInterceptorBuilder.stateless()
                .maxAttempts(5)
                .backOffOptions(500, 2.0, 10_000)
                .recoverer(new RejectAndDontRequeueRecoverer())
                .build());
        return factory;
    }
}
