package com.elearning.user.config;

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
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    private static final Logger log = LoggerFactory.getLogger(RabbitMQConfig.class);

    public static final String SKILLORA_EXCHANGE = "skillora.events";
    public static final String SKILLORA_DLX = "skillora.dlx";

    // Outgoing routing keys
    public static final String USER_REGISTERED_ROUTING_KEY = "user.registered";
    public static final String USER_ACTIVATED_ROUTING_KEY = "user.activated";
    public static final String USER_DEACTIVATED_ROUTING_KEY = "user.deactivated";
    public static final String USER_DELETED_ROUTING_KEY = "user.deleted";
    public static final String USER_DELETION_REQUESTED_ROUTING_KEY = "user.deletion_requested";
    public static final String USER_DELETION_COMPLETED_ROUTING_KEY = "user.deletion.completed";

    // Incoming queues & DLQs
    public static final String COMPLAINT_EVENTS_QUEUE = "user-service.complaint-events";
    public static final String COMPLAINT_EVENTS_DLQ = COMPLAINT_EVENTS_QUEUE + ".dlq";
    public static final String NOTIFICATIONS_QUEUE = "user-service.notifications";
    public static final String NOTIFICATIONS_DLQ = NOTIFICATIONS_QUEUE + ".dlq";
    public static final String USER_DELETION_COMPLETIONS_QUEUE = "user-service.user-deletion-completions";
    public static final String USER_DELETION_COMPLETIONS_DLQ = USER_DELETION_COMPLETIONS_QUEUE + ".dlq";

    @Bean
    public TopicExchange skilloraEventsExchange() {
        return new TopicExchange(SKILLORA_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange skilloraDlxExchange() {
        // Declared as TopicExchange to match payment-service and avoid PRECONDITION_FAILED.
        return new TopicExchange(SKILLORA_DLX, true, false);
    }

    @Bean
    public Queue complaintEventsQueue() {
        return QueueBuilder.durable(COMPLAINT_EVENTS_QUEUE)
                .deadLetterExchange(SKILLORA_DLX)
                .deadLetterRoutingKey(COMPLAINT_EVENTS_DLQ)
                .build();
    }

    @Bean
    public Queue complaintEventsDlq() {
        return QueueBuilder.durable(COMPLAINT_EVENTS_DLQ).build();
    }

    @Bean
    public Binding complaintEventsBinding(
            @Qualifier("complaintEventsQueue") Queue queue,
            @Qualifier("skilloraEventsExchange") TopicExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with("complaint.#");
    }

    @Bean
    public Binding complaintEventsDlqBinding(
            @Qualifier("complaintEventsDlq") Queue dlq,
            @Qualifier("skilloraDlxExchange") TopicExchange dlx) {
        return BindingBuilder.bind(dlq).to(dlx).with(COMPLAINT_EVENTS_DLQ);
    }

    @Bean
    public Queue notificationsQueue() {
        return QueueBuilder.durable(NOTIFICATIONS_QUEUE)
                .deadLetterExchange(SKILLORA_DLX)
                .deadLetterRoutingKey(NOTIFICATIONS_DLQ)
                .build();
    }

    @Bean
    public Queue notificationsDlq() {
        return QueueBuilder.durable(NOTIFICATIONS_DLQ).build();
    }

    @Bean
    public Binding notificationsPaymentBinding(
            @Qualifier("notificationsQueue") Queue queue,
            @Qualifier("skilloraEventsExchange") TopicExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with("payment.#");
    }

    @Bean
    public Binding notificationsClassBinding(
            @Qualifier("notificationsQueue") Queue queue,
            @Qualifier("skilloraEventsExchange") TopicExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with("class.#");
    }

    @Bean
    public Binding notificationsCourseBinding(
            @Qualifier("notificationsQueue") Queue queue,
            @Qualifier("skilloraEventsExchange") TopicExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with("course.#");
    }

    @Bean
    public Binding notificationsExamBinding(
            @Qualifier("notificationsQueue") Queue queue,
            @Qualifier("skilloraEventsExchange") TopicExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with("exam.#");
    }

    @Bean
    public Binding notificationsForumBinding(
            @Qualifier("notificationsQueue") Queue queue,
            @Qualifier("skilloraEventsExchange") TopicExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with("forum.#");
    }

    @Bean
    public Binding notificationsDlqBinding(
            @Qualifier("notificationsDlq") Queue dlq,
            @Qualifier("skilloraDlxExchange") TopicExchange dlx) {
        return BindingBuilder.bind(dlq).to(dlx).with(NOTIFICATIONS_DLQ);
    }

    @Bean
    public Queue userDeletionCompletionsQueue() {
        return QueueBuilder.durable(USER_DELETION_COMPLETIONS_QUEUE)
                .deadLetterExchange(SKILLORA_DLX)
                .deadLetterRoutingKey(USER_DELETION_COMPLETIONS_DLQ)
                .build();
    }

    @Bean
    public Queue userDeletionCompletionsDlq() {
        return QueueBuilder.durable(USER_DELETION_COMPLETIONS_DLQ).build();
    }

    @Bean
    public Binding userDeletionCompletionsBinding(
            @Qualifier("userDeletionCompletionsQueue") Queue queue,
            @Qualifier("skilloraEventsExchange") TopicExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(USER_DELETION_COMPLETED_ROUTING_KEY);
    }

    @Bean
    public Binding userDeletionCompletionsDlqBinding(
            @Qualifier("userDeletionCompletionsDlq") Queue dlq,
            @Qualifier("skilloraDlxExchange") TopicExchange dlx) {
        return BindingBuilder.bind(dlq).to(dlx).with(USER_DELETION_COMPLETIONS_DLQ);
    }

    @Bean
    public MessageConverter jackson2JsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                         MessageConverter messageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter);
        template.setMandatory(true);
        template.setReturnsCallback(returned -> log.error(
                "Unrouted RabbitMQ message: exchange={} routingKey={} replyCode={} replyText={} messageId={}",
                returned.getExchange(),
                returned.getRoutingKey(),
                returned.getReplyCode(),
                returned.getReplyText(),
                returned.getMessage().getMessageProperties().getMessageId()
        ));
        return template;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            MessageConverter messageConverter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        factory.setDefaultRequeueRejected(false);
        factory.setAdviceChain(RetryInterceptorBuilder.stateless()
                .maxAttempts(5)
                .backOffOptions(500, 2.0, 10000)
                .recoverer(new RejectAndDontRequeueRecoverer())
                .build());
        return factory;
    }
}
