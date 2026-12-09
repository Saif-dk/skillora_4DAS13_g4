package tn.esprit.skillora.payment.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PaymentMessagingConfig {

    public static final String COURSE_EXCHANGE = "skillora.events";
    public static final String CLASSE_EXCHANGE = "payment.exchange";
    public static final String PAYMENT_SUCCEEDED_ROUTING_KEY = "payment.succeeded";

    @Bean
    TopicExchange courseEventsExchange() {
        return new TopicExchange(COURSE_EXCHANGE, true, false);
    }

    @Bean
    TopicExchange classePaymentExchange() {
        return new TopicExchange(CLASSE_EXCHANGE, true, false);
    }

    @Bean
    MessageConverter paymentJsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
