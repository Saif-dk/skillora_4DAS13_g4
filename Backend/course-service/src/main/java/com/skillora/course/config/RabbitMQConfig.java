package com.skillora.course.config;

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
public class RabbitMQConfig {

    public static final String SKILLORA_EXCHANGE = "skillora.events";
    public static final String DLX_NAME = "skillora.events.dlx";
    public static final String QUEUE_NAME = "course-service.events";
    public static final String DLQ_NAME = "course-service.events.dlq";
    public static final String COURSE_CREATED_ROUTING_KEY = "course.created";

    @Bean
    public TopicExchange skilloraExchange() {
        return new TopicExchange(SKILLORA_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange skilloraEventsDlx() {
        return new DirectExchange(DLX_NAME, true, false);
    }

    @Bean
    public Queue courseEventsQueue() {
        return QueueBuilder.durable(QUEUE_NAME)
                .withArgument("x-dead-letter-exchange", DLX_NAME)
                .withArgument("x-dead-letter-routing-key", DLQ_NAME)
                .build();
    }

    @Bean
    public Queue courseEventsDlq() {
        return QueueBuilder.durable(DLQ_NAME).build();
    }

    @Bean
    public Binding paymentEventsBinding(Queue courseEventsQueue, TopicExchange skilloraExchange) {
        return BindingBuilder.bind(courseEventsQueue).to(skilloraExchange).with("payment.#");
    }

    @Bean
    public Binding userEventsBinding(Queue courseEventsQueue, TopicExchange skilloraExchange) {
        return BindingBuilder.bind(courseEventsQueue).to(skilloraExchange).with("user.#");
    }

    @Bean
    public Binding classEventsBinding(Queue courseEventsQueue, TopicExchange skilloraExchange) {
        return BindingBuilder.bind(courseEventsQueue).to(skilloraExchange).with("class.#");
    }

    @Bean
    public Binding courseEventsDlqBinding(Queue courseEventsDlq, DirectExchange skilloraEventsDlx) {
        return BindingBuilder.bind(courseEventsDlq).to(skilloraEventsDlx).with(DLQ_NAME);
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
