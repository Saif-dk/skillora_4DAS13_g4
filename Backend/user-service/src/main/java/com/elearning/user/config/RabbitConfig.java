package com.elearning.user.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE_NAME = "skillora.events";
    public static final String DLX_NAME = "skillora.events.dlx";

    public static final String USER_COMPLAINT_QUEUE = "user-service.complaint-events";
    public static final String USER_COMPLAINT_DLQ = "user-service.complaint-events.dlq";
    public static final String COMPLAINT_BINDING_KEY = "complaint.#";

    public static final String COMPLAINT_USER_QUEUE = "complaint-service.user-events";
    public static final String COMPLAINT_USER_DLQ = "complaint-service.user-events.dlq";
    public static final String USER_BINDING_KEY = "user.#";

    public static final String USER_NOTIFICATIONS_QUEUE = "user-service.notifications";
    public static final String USER_NOTIFICATIONS_DLQ = "user-service.notifications.dlq";

    public static final String ROUTING_USER_ACTIVATED = "user.activated";
    public static final String ROUTING_USER_DEACTIVATED = "user.deactivated";
    public static final String ROUTING_USER_DELETED = "user.deleted";

    @Bean
    public TopicExchange skilloraEventsExchange() {
        return new TopicExchange(EXCHANGE_NAME, true, false);
    }

    @Bean
    public DirectExchange skilloraEventsDlx() {
        return new DirectExchange(DLX_NAME, true, false);
    }

    @Bean
    public Queue userComplaintEventsQueue() {
        return QueueBuilder.durable(USER_COMPLAINT_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_NAME)
                .withArgument("x-dead-letter-routing-key", USER_COMPLAINT_DLQ)
                .build();
    }

    @Bean
    public Queue userComplaintEventsDlq() {
        return QueueBuilder.durable(USER_COMPLAINT_DLQ).build();
    }

    @Bean
    public Binding userComplaintEventsBinding(Queue userComplaintEventsQueue, TopicExchange skilloraEventsExchange) {
        return BindingBuilder.bind(userComplaintEventsQueue).to(skilloraEventsExchange).with(COMPLAINT_BINDING_KEY);
    }

    @Bean
    public Binding userComplaintEventsDlqBinding(Queue userComplaintEventsDlq, DirectExchange skilloraEventsDlx) {
        return BindingBuilder.bind(userComplaintEventsDlq).to(skilloraEventsDlx).with(USER_COMPLAINT_DLQ);
    }

    @Bean
    public Queue complaintUserEventsQueue() {
        return QueueBuilder.durable(COMPLAINT_USER_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_NAME)
                .withArgument("x-dead-letter-routing-key", COMPLAINT_USER_DLQ)
                .build();
    }

    @Bean
    public Queue complaintUserEventsDlq() {
        return QueueBuilder.durable(COMPLAINT_USER_DLQ).build();
    }

    @Bean
    public Binding complaintUserEventsBinding(Queue complaintUserEventsQueue, TopicExchange skilloraEventsExchange) {
        return BindingBuilder.bind(complaintUserEventsQueue).to(skilloraEventsExchange).with(USER_BINDING_KEY);
    }

    @Bean
    public Binding complaintUserEventsDlqBinding(Queue complaintUserEventsDlq, DirectExchange skilloraEventsDlx) {
        return BindingBuilder.bind(complaintUserEventsDlq).to(skilloraEventsDlx).with(COMPLAINT_USER_DLQ);
    }

    @Bean
    public Queue userNotificationsQueue() {
        return QueueBuilder.durable(USER_NOTIFICATIONS_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_NAME)
                .withArgument("x-dead-letter-routing-key", USER_NOTIFICATIONS_DLQ)
                .build();
    }

    @Bean
    public Queue userNotificationsDlq() {
        return QueueBuilder.durable(USER_NOTIFICATIONS_DLQ).build();
    }

    @Bean
    public Binding notificationsPaymentBinding(Queue userNotificationsQueue, TopicExchange skilloraEventsExchange) {
        return BindingBuilder.bind(userNotificationsQueue).to(skilloraEventsExchange).with("payment.#");
    }

    @Bean
    public Binding notificationsClassBinding(Queue userNotificationsQueue, TopicExchange skilloraEventsExchange) {
        return BindingBuilder.bind(userNotificationsQueue).to(skilloraEventsExchange).with("class.#");
    }

    @Bean
    public Binding notificationsCourseBinding(Queue userNotificationsQueue, TopicExchange skilloraEventsExchange) {
        return BindingBuilder.bind(userNotificationsQueue).to(skilloraEventsExchange).with("course.#");
    }

    @Bean
    public Binding notificationsExamBinding(Queue userNotificationsQueue, TopicExchange skilloraEventsExchange) {
        return BindingBuilder.bind(userNotificationsQueue).to(skilloraEventsExchange).with("exam.#");
    }

    @Bean
    public Binding notificationsForumBinding(Queue userNotificationsQueue, TopicExchange skilloraEventsExchange) {
        return BindingBuilder.bind(userNotificationsQueue).to(skilloraEventsExchange).with("forum.#");
    }

    @Bean
    public Binding userNotificationsDlqBinding(Queue userNotificationsDlq, DirectExchange skilloraEventsDlx) {
        return BindingBuilder.bind(userNotificationsDlq).to(skilloraEventsDlx).with(USER_NOTIFICATIONS_DLQ);
    }

    @Bean
    public Jackson2JsonMessageConverter jackson2JsonMessageConverter(ObjectMapper objectMapper) {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(objectMapper);
        DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
        typeMapper.setTypePrecedence(Jackson2JavaTypeMapper.TypePrecedence.INFERRED);
        typeMapper.addTrustedPackages("*");
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                         Jackson2JsonMessageConverter messageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter);
        return template;
    }
}
