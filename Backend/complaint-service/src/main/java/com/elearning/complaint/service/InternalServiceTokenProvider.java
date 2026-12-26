package com.elearning.complaint.service;

import com.elearning.complaint.client.ServiceTokenRequest;
import com.elearning.complaint.client.ServiceTokenResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import com.elearning.complaint.exception.DependencyUnavailableException;

import java.time.Instant;

@Service
public class InternalServiceTokenProvider {

    private final RestClient restClient;
    private final String userServiceUrl;
    private final String clientId;
    private final String clientSecret;

    private String accessToken;
    private Instant expiresAt = Instant.EPOCH;

    public InternalServiceTokenProvider(
            RestClient.Builder builder,
            @Value("${app.user-service.base-url}") String userServiceUrl,
            @Value("${app.service-token.client-id}") String clientId,
            @Value("${app.service-token.client-secret:}") String clientSecret
    ) {
        this.restClient = builder.build();
        this.userServiceUrl = userServiceUrl;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public synchronized String getToken() {
        if (accessToken != null &&
                Instant.now().isBefore(expiresAt.minusSeconds(30))) {
            return accessToken;
        }

        if (clientId.isBlank() || clientSecret.isBlank()) {
            throw new IllegalStateException(
                    "Complaint Service credentials are not configured"
            );
        }

        try {
            ServiceTokenResponse response = restClient.post()
                    .uri(userServiceUrl + "/api/v1/auth/service-token")
                    .body(new ServiceTokenRequest(clientId, clientSecret))
                    .retrieve()
                    .body(ServiceTokenResponse.class);

            if (response == null ||
                    response.accessToken() == null ||
                    response.accessToken().isBlank() ||
                    response.expiresIn() <= 0) {
                throw new IllegalStateException(
                        "User Service returned an invalid service token"
                );
            }

            accessToken = response.accessToken();
            expiresAt = Instant.now().plusSeconds(response.expiresIn());

            return accessToken;

        } catch (RestClientException exception) {
            throw new DependencyUnavailableException(
                    "User Service is unavailable while requesting an internal token",
                    exception
            );
        }
    }
}
