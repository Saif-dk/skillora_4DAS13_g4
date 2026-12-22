package tn.esprit.classe.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Qualifier;

@Configuration
public class ExamenEventsConfig {

    public static final String SKILLORA_EXCHANGE = "skillora.events";
    public static final String EXAMEN_PUBLIE_QUEUE = "classroom.exam.published";
    public static final String EXAMEN_PUBLIE_ROUTING_KEY = "exam.published";

    @Bean
    Queue examenPublieQueue() {
        return QueueBuilder.durable(EXAMEN_PUBLIE_QUEUE).build();
    }

    @Bean
    Binding examenPublieBinding(@Qualifier("skilloraEventsExchange") TopicExchange skilloraEventsExchange) {
        return BindingBuilder.bind(examenPublieQueue())
                .to(skilloraEventsExchange)
                .with(EXAMEN_PUBLIE_ROUTING_KEY);
    }
}