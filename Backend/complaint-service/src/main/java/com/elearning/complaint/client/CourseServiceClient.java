package com.elearning.complaint.client;

import com.elearning.complaint.exception.DependencyUnavailableException;
import com.elearning.complaint.exception.ResourceNotFoundException;
import com.elearning.complaint.service.InternalServiceTokenProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class CourseServiceClient {

    private final RestClient restClient;
    private final String courseServiceUrl;
    private final InternalServiceTokenProvider tokenProvider;

    public CourseServiceClient(
            RestClient.Builder builder,
            @Value("${app.course-service.base-url}") String courseServiceUrl,
            InternalServiceTokenProvider tokenProvider
    ) {
        this.restClient = builder.build();
        this.courseServiceUrl = courseServiceUrl;
        this.tokenProvider = tokenProvider;
    }

    public void validateCourse(Long courseId) {
        String token = tokenProvider.getToken();

        try {
            restClient.get()
                    .uri(courseServiceUrl + "/api/v1/internal/courses/{id}", courseId)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .toBodilessEntity();

        } catch (HttpClientErrorException.NotFound exception) {
            throw new ResourceNotFoundException(
                    "Cours introuvable : " + courseId
            );

        } catch (RestClientException exception) {
            throw new DependencyUnavailableException(
                    "Course Service is unavailable or rejected the internal request",
                    exception
            );
        }
    }
}