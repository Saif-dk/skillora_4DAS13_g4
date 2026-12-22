package com.skillora.course.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String SKILLORA_EXCHANGE = "skillora.events";
    public static final String COURSE_UNPUBLISHED_ROUTING_KEY = "course.unpublished";

    @Bean
    public TopicExchange skilloraExchange() {
        return new TopicExchange(SKILLORA_EXCHANGE);
    }

    @Bean
    public MessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
