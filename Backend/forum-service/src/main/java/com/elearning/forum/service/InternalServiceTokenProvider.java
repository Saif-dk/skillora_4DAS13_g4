package com.elearning.forum.service;

import com.elearning.forum.client.ServiceTokenRequest;
import com.elearning.forum.client.ServiceTokenResponse;
import com.elearning.forum.client.UserServiceClient;
import feign.FeignException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class InternalServiceTokenProvider {

    private final UserServiceClient userServiceClient;
    private final String clientId;
    private final String clientSecret;

    private String accessToken;
    private Instant expiresAt = Instant.EPOCH;

    public InternalServiceTokenProvider(
            UserServiceClient userServiceClient,
            @Value("${app.service-token.client-id:}") String clientId,
            @Value("${app.service-token.client-secret:}") String clientSecret
    ) {
        this.userServiceClient = userServiceClient;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public synchronized String getToken() {
        if (accessToken != null && Instant.now().isBefore(expiresAt.minusSeconds(30))) {
            return accessToken;
        }

        if (clientId.isBlank() || clientSecret.isBlank()) {
            throw new IllegalStateException("Forum service credentials are not configured");
        }

        try {
            ServiceTokenResponse response = userServiceClient.issueServiceToken(
                    new ServiceTokenRequest(clientId, clientSecret)
            );

            if (response == null
                    || response.accessToken() == null
                    || response.accessToken().isBlank()
                    || response.expiresIn() <= 0) {
                throw new IllegalStateException("User service returned an invalid service token");
            }

            accessToken = response.accessToken();
            expiresAt = Instant.now().plusSeconds(response.expiresIn());

            return accessToken;

        } catch (FeignException exception) {
            throw new IllegalStateException(
                    "User service cannot issue an internal service token", exception
            );
        }
    }
}