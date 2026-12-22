package tn.esprit.examen.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tn.esprit.examen.config.RabbitMQConfig;
import tn.esprit.examen.model.Examen;

import java.time.Instant;
import java.util.UUID;

@Component
public class ExamenEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(ExamenEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final boolean enabled;

    public ExamenEventPublisher(RabbitTemplate rabbitTemplate,
                                @Value("${skillora.events.enabled:true}") boolean enabled) {
        this.rabbitTemplate = rabbitTemplate;
        this.enabled = enabled;
    }

    public void publierExamenPublie(Examen examen, int nombreQuestions) {
        Instant now = Instant.now();
        ExamenPublieEvent event = new ExamenPublieEvent(
                UUID.randomUUID().toString(),
                "ExamPublished",
                1,
                now,
                "skillora-assessment-service",
                UUID.randomUUID().toString(),
                new ExamenPublieEvent.Data(
                        examen.getId(),
                        examen.getCourseId(),
                        null,
                        examen.getTitre(),
                        examen.getDateExamen() == null ? null : examen.getDateExamen().atZone(java.time.ZoneId.systemDefault()).toInstant(),
                        now));

        if (!enabled) {
            log.info("ExamenPublie non publié (événements désactivés) eventId={} examenId={}",
                    event.eventId(), event.data().examId());
            return;
        }

        try {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.EXAMEN_PUBLIE_ROUTING_KEY,
                    event);
            log.info("Événement ExamPublished envoyé à RabbitMQ eventId={} examId={}",
                    event.eventId(), event.data().examId());
        } catch (AmqpException e) {
            // La publication ne doit pas faire échouer l'API : l'examen est déjà publié en base.
            log.warn("RabbitMQ indisponible, ExamenPublie non publié eventId={} examenId={} : {}",
                    event.eventId(), event.data().examId(), e.getMessage());
        }
    }
}