package tn.esprit.examen.messaging;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.examen.config.RabbitMQConfig;
import tn.esprit.examen.dto.CourseUnpublishedEvent;
import tn.esprit.examen.service.CourseLifecycleService;

@Component
@RequiredArgsConstructor
public class CourseLifecycleListener {

    private final CourseLifecycleService courseLifecycleService;

    @RabbitListener(queues = RabbitMQConfig.COURSE_UNPUBLISHED_QUEUE)
    public void onCourseUnpublished(CourseUnpublishedEvent event) {
        courseLifecycleService.handleCourseUnpublished(event);
    }
}
