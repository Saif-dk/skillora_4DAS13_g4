package com.skillora.course.event;

public record CourseLifecyclePayload(Long courseId, String teacherId, String title) {
}
