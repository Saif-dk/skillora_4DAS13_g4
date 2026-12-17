package com.skillora.course.service;

import com.skillora.course.api.exception.ForbiddenOperationException;
import com.skillora.course.domain.entity.Course;
import com.skillora.course.domain.enumeration.CourseStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CourseAccessPolicyTest {

    private final CourseAccessPolicy policy = new CourseAccessPolicy();

    @Test
    void adminCanViewAndModifyAnyCourse() {
        Course draft = course("teacher-99", CourseStatus.DRAFT);

        assertThat(policy.canView(draft, "user-1", "ADMIN")).isTrue();
        assertThat(policy.canModify(draft, "user-1", "ADMIN")).isTrue();
        assertThat(policy.canView(draft, "user-1", "ROLE_ADMIN")).isTrue();
        assertThat(policy.canModify(draft, "user-1", "role_admin")).isTrue();
    }

    @Test
    void ownerCanViewAndModifyOwnCourseEvenWhenDraft() {
        Course draft = course("teacher-42", CourseStatus.DRAFT);

        assertThat(policy.canView(draft, "teacher-42", "TEACHER")).isTrue();
        assertThat(policy.canModify(draft, "teacher-42", "TEACHER")).isTrue();
    }

    @Test
    void otherUsersCanOnlyViewPublishedCourses() {
        Course draft = course("teacher-42", CourseStatus.DRAFT);
        Course published = course("teacher-42", CourseStatus.PUBLISHED);

        assertThat(policy.canView(draft, "user-7", "STUDENT")).isFalse();
        assertThat(policy.canModify(draft, "user-7", "STUDENT")).isFalse();
        assertThat(policy.canView(published, "user-7", "STUDENT")).isTrue();
        assertThat(policy.canModify(published, "user-7", "TEACHER")).isFalse();
        assertThat(policy.canView(null, "user-7", "ADMIN")).isFalse();
        assertThat(policy.canModify(null, "user-7", "ADMIN")).isFalse();
    }

    @Test
    void requireMethodsThrowForbiddenOperationException() {
        Course draft = course("teacher-42", CourseStatus.DRAFT);

        assertThatThrownBy(() -> policy.requireCanView(draft, "user-7", "STUDENT"))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> policy.requireCanModify(draft, "user-7", "STUDENT"))
                .isInstanceOf(ForbiddenOperationException.class);
        policy.requireCanModify(draft, "teacher-42", "TEACHER");
        policy.requireCanView(draft, "user-7", "ADMIN");
    }

    private Course course(String teacherId, CourseStatus status) {
        Course course = new Course();
        course.setId(1L);
        course.setTeacherId(teacherId);
        course.setStatus(status);
        return course;
    }
}
