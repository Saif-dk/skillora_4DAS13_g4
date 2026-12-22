package tn.esprit.classe.messaging;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.classe.config.RabbitMQConfig;
import tn.esprit.classe.dto.CourseUnpublishedEvent;
import tn.esprit.classe.service.PaymentEventService;

@Component
@RequiredArgsConstructor
public class CourseEventsListener {

    private final PaymentEventService paymentEventService;

    @RabbitListener(queues = RabbitMQConfig.Q_COURSE_UNPUBLISHED)
    public void onCourseUnpublished(CourseUnpublishedEvent event) {
        String eventId = event == null ? null : event.getEventId();
        String courseId = (event != null && event.getData() != null) ? event.getData().getCourseId() : null;
        paymentEventService.handleCourseUnpublished(eventId, courseId);
    }
}
