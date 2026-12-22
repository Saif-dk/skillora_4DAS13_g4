package com.skillora.course.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String SKILLORA_EXCHANGE = "skillora.events";
    public static final String COURSE_UNPUBLISHED_ROUTING_KEY = "course.unpublished";
    public static final String USER_DELETION_REQUESTED_ROUTING_KEY = "user.deletion_requested";
    public static final String USER_DELETION_COMPLETED_ROUTING_KEY = "user.deletion.completed";
    public static final String USER_DELETION_QUEUE = "course.user.deletion_requested";
    public static final String USER_DELETION_DLQ = USER_DELETION_QUEUE + ".dlq";

    @Bean
    public TopicExchange skilloraExchange() {
        return new TopicExchange(SKILLORA_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange skilloraDlx() {
        return new TopicExchange("skillora.dlx", true, false);
    }

    @Bean
    public Declarables userDeletionTopology() {
        Queue queue = QueueBuilder.durable(USER_DELETION_QUEUE)
                .deadLetterExchange("skillora.dlx")
                .deadLetterRoutingKey(USER_DELETION_DLQ)
                .build();
        Queue dlq = QueueBuilder.durable(USER_DELETION_DLQ).build();
        return new Declarables(
                queue,
                dlq,
                BindingBuilder.bind(queue).to(skilloraExchange()).with(USER_DELETION_REQUESTED_ROUTING_KEY),
                BindingBuilder.bind(dlq).to(skilloraDlx()).with(USER_DELETION_DLQ)
        );
    }

    @Bean
    public MessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory, MessageConverter jackson2JsonMessageConverter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jackson2JsonMessageConverter);
        factory.setDefaultRequeueRejected(false);
        factory.setAdviceChain(RetryInterceptorBuilder.stateless()
                .maxAttempts(5)
                .backOffOptions(500, 2.0, 10000)
                .recoverer(new RejectAndDontRequeueRecoverer())
                .build());
        return factory;
    }
}
