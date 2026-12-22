package tn.esprit.classe.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.classe.config.ExamenEventsConfig;
import tn.esprit.classe.dto.ExamenPublieEvent;

@Component
public class ExamenPublieListener {

    private static final Logger log = LoggerFactory.getLogger(ExamenPublieListener.class);

    @RabbitListener(queues = ExamenEventsConfig.EXAMEN_PUBLIE_QUEUE)
    public void onExamenPublie(ExamenPublieEvent event) {
        log.info("=== NOUVEL EXAMEN PUBLIE === {} (cours {}, {} min, {} questions) eventId={}",
                event.getTitre(), event.getCourseId(), event.getDuree(),
                event.getNombreQuestions(), event.getEventId());
    }
}