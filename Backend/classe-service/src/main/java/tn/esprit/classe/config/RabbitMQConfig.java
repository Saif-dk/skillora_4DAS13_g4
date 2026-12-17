package tn.esprit.classe.config;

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

    public static final String EXCHANGE_NAME = "skillora.events";
    public static final String DLX_NAME = "skillora.events.dlx";
    public static final String QUEUE_NAME = "classe-service.events";
    public static final String DLQ_NAME = "classe-service.events.dlq";

    @Bean
    public TopicExchange skilloraEventsExchange() {
        return new TopicExchange(EXCHANGE_NAME, true, false);
    }

    @Bean
    public DirectExchange skilloraEventsDlx() {
        return new DirectExchange(DLX_NAME, true, false);
    }

    @Bean
    public Queue classeEventsQueue() {
        return QueueBuilder.durable(QUEUE_NAME)
                .withArgument("x-dead-letter-exchange", DLX_NAME)
                .withArgument("x-dead-letter-routing-key", DLQ_NAME)
                .build();
    }

    @Bean
    public Queue classeEventsDlq() {
        return QueueBuilder.durable(DLQ_NAME).build();
    }

    @Bean
    public Binding paymentEventsBinding(Queue classeEventsQueue, TopicExchange skilloraEventsExchange) {
        return BindingBuilder.bind(classeEventsQueue).to(skilloraEventsExchange).with("payment.#");
    }

    @Bean
    public Binding courseEventsBinding(Queue classeEventsQueue, TopicExchange skilloraEventsExchange) {
        return BindingBuilder.bind(classeEventsQueue).to(skilloraEventsExchange).with("course.#");
    }

    @Bean
    public Binding userEventsBinding(Queue classeEventsQueue, TopicExchange skilloraEventsExchange) {
        return BindingBuilder.bind(classeEventsQueue).to(skilloraEventsExchange).with("user.#");
    }

    @Bean
    public Binding classeEventsDlqBinding(Queue classeEventsDlq, DirectExchange skilloraEventsDlx) {
        return BindingBuilder.bind(classeEventsDlq).to(skilloraEventsDlx).with(DLQ_NAME);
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
