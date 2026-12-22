package tn.esprit.classe.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "skillora.events";
    public static final String DLX = "skillora.dlx";

    public static final String RK_PAYMENT_SUCCEEDED = "payment.succeeded";
    public static final String RK_PAYMENT_FAILED = "payment.failed";
    public static final String RK_PAYMENT_REFUNDED = "payment.refunded";
    public static final String RK_COURSE_UNPUBLISHED = "course.unpublished";
    public static final String RK_USER_DELETION_REQUESTED = "user.deletion_requested";
    public static final String RK_USER_DELETION_COMPLETED = "user.deletion.completed";
    public static final String RK_ENROLLMENT_ACTIVATED = "enrollment.activated";
    public static final String RK_ENROLLMENT_CANCELLED = "enrollment.cancelled";
    public static final String RK_ENROLLMENT_ACTIVATION_FAILED = "enrollment.activation_failed";

    public static final String Q_PAYMENT_SUCCEEDED = "classroom.payment.succeeded";
    public static final String Q_PAYMENT_FAILED = "classroom.payment.failed";
    public static final String Q_PAYMENT_REFUNDED = "classroom.payment.refunded";
    public static final String Q_COURSE_UNPUBLISHED = "classroom.course.unpublished";
    public static final String Q_USER_DELETION_REQUESTED = "classroom.user.deletion_requested";

    @Bean
    TopicExchange skilloraEventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    TopicExchange skilloraDlx() {
        return new TopicExchange(DLX, true, false);
    }

    @Bean
    Declarables classroomTopology() {
        Queue qSucceeded = durableWithDlq(Q_PAYMENT_SUCCEEDED);
        Queue qFailed = durableWithDlq(Q_PAYMENT_FAILED);
        Queue qRefunded = durableWithDlq(Q_PAYMENT_REFUNDED);
        Queue qCourse = durableWithDlq(Q_COURSE_UNPUBLISHED);
        Queue qUserDeletion = durableWithDlq(Q_USER_DELETION_REQUESTED);

        Queue dlqSucceeded = QueueBuilder.durable(Q_PAYMENT_SUCCEEDED + ".dlq").build();
        Queue dlqFailed = QueueBuilder.durable(Q_PAYMENT_FAILED + ".dlq").build();
        Queue dlqRefunded = QueueBuilder.durable(Q_PAYMENT_REFUNDED + ".dlq").build();
        Queue dlqCourse = QueueBuilder.durable(Q_COURSE_UNPUBLISHED + ".dlq").build();
        Queue dlqUserDeletion = QueueBuilder.durable(Q_USER_DELETION_REQUESTED + ".dlq").build();

        TopicExchange ex = skilloraEventsExchange();
        TopicExchange dlx = skilloraDlx();
        return new Declarables(
                qSucceeded, qFailed, qRefunded, qCourse, qUserDeletion,
                dlqSucceeded, dlqFailed, dlqRefunded, dlqCourse, dlqUserDeletion,
                BindingBuilder.bind(qSucceeded).to(ex).with(RK_PAYMENT_SUCCEEDED),
                BindingBuilder.bind(qFailed).to(ex).with(RK_PAYMENT_FAILED),
                BindingBuilder.bind(qRefunded).to(ex).with(RK_PAYMENT_REFUNDED),
                BindingBuilder.bind(qCourse).to(ex).with(RK_COURSE_UNPUBLISHED),
                BindingBuilder.bind(qUserDeletion).to(ex).with(RK_USER_DELETION_REQUESTED),
                BindingBuilder.bind(dlqSucceeded).to(dlx).with(Q_PAYMENT_SUCCEEDED),
                BindingBuilder.bind(dlqFailed).to(dlx).with(Q_PAYMENT_FAILED),
                BindingBuilder.bind(dlqRefunded).to(dlx).with(Q_PAYMENT_REFUNDED),
                BindingBuilder.bind(dlqCourse).to(dlx).with(Q_COURSE_UNPUBLISHED),
                BindingBuilder.bind(dlqUserDeletion).to(dlx).with(Q_USER_DELETION_REQUESTED)
        );
    }

    private Queue durableWithDlq(String queue) {
        return QueueBuilder.durable(queue)
                .withArgument("x-dead-letter-exchange", DLX)
                .withArgument("x-dead-letter-routing-key", queue)
                .build();
    }

    @Bean
    MessageConverter jacksonJsonMessageConverter() {
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter();
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }

    @Bean
    RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter);
        return template;
    }
}
