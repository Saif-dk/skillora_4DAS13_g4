package tn.esprit.skillora.payment.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PaymentMessagingConfig {

    public static final String EVENTS_EXCHANGE = "skillora.events";
    public static final String DEAD_LETTER_EXCHANGE = "skillora.dlx";
    public static final String ACTIVATION_FAILED_QUEUE = "payment.enrollment.activation_failed";
    public static final String ACTIVATION_FAILED_DLQ = ACTIVATION_FAILED_QUEUE + ".dlq";
    public static final String ACTIVATION_FAILED_ROUTING_KEY = "enrollment.activation_failed";
    public static final String USER_DELETION_QUEUE = "payment.user.deletion_requested";
    public static final String USER_DELETION_DLQ = USER_DELETION_QUEUE + ".dlq";
    public static final String USER_DELETION_ROUTING_KEY = "user.deletion_requested";

    @Bean
    TopicExchange paymentEventsExchange() {
        return new TopicExchange(EVENTS_EXCHANGE, true, false);
    }

    @Bean
    TopicExchange paymentDeadLetterExchange() {
        return new TopicExchange(DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    Queue activationFailedQueue() {
        return QueueBuilder.durable(ACTIVATION_FAILED_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(ACTIVATION_FAILED_DLQ)
                .build();
    }

    @Bean
    Queue activationFailedDeadLetterQueue() {
        return QueueBuilder.durable(ACTIVATION_FAILED_DLQ).build();
    }

    @Bean
    Binding activationFailedBinding(
            @Qualifier("activationFailedQueue") Queue activationFailedQueue,
            @Qualifier("paymentEventsExchange") TopicExchange paymentEventsExchange) {
        return BindingBuilder.bind(activationFailedQueue)
                .to(paymentEventsExchange)
                .with(ACTIVATION_FAILED_ROUTING_KEY);
    }

    @Bean
    Binding activationFailedDeadLetterBinding(
            @Qualifier("activationFailedDeadLetterQueue") Queue activationFailedDeadLetterQueue,
            @Qualifier("paymentDeadLetterExchange") TopicExchange paymentDeadLetterExchange) {
        return BindingBuilder.bind(activationFailedDeadLetterQueue)
                .to(paymentDeadLetterExchange)
                .with(ACTIVATION_FAILED_DLQ);
    }

    @Bean
    Queue userDeletionRequestedQueue() {
        return QueueBuilder.durable(USER_DELETION_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(USER_DELETION_DLQ)
                .build();
    }

    @Bean
    Queue userDeletionRequestedDeadLetterQueue() {
        return QueueBuilder.durable(USER_DELETION_DLQ).build();
    }

    @Bean
    Binding userDeletionRequestedBinding(
            @Qualifier("userDeletionRequestedQueue") Queue queue,
            @Qualifier("paymentEventsExchange") TopicExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(USER_DELETION_ROUTING_KEY);
    }

    @Bean
    Binding userDeletionRequestedDeadLetterBinding(
            @Qualifier("userDeletionRequestedDeadLetterQueue") Queue dlq,
            @Qualifier("paymentDeadLetterExchange") TopicExchange exchange) {
        return BindingBuilder.bind(dlq).to(exchange).with(USER_DELETION_DLQ);
    }

    @Bean
    MessageConverter paymentJsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory, MessageConverter paymentJsonMessageConverter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(paymentJsonMessageConverter);
        factory.setDefaultRequeueRejected(false);
        factory.setAdviceChain(RetryInterceptorBuilder.stateless()
                .maxAttempts(5)
                .backOffOptions(500, 2.0, 10000)
                .recoverer(new RejectAndDontRequeueRecoverer())
                .build());
        return factory;
    }
}
