package tn.esprit.examen.service;

import feign.FeignException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tn.esprit.examen.client.ServiceTokenRequest;
import tn.esprit.examen.client.ServiceTokenResponse;
import tn.esprit.examen.client.UserServiceClient;
import tn.esprit.examen.exception.ServiceUnavailableException;

import java.time.Instant;

@Service
public class InternalServiceTokenProvider {

    private final UserServiceClient userServiceClient;
    private final String clientId;
    private final String clientSecret;
    private String accessToken;
    private Instant expiresAt = Instant.EPOCH;

    public InternalServiceTokenProvider(UserServiceClient userServiceClient,
                                        @Value("${app.service-token.client-id:assessment-service}") String clientId,
                                        @Value("${app.service-token.client-secret:}") String clientSecret) {
        this.userServiceClient = userServiceClient;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public synchronized String getToken() {
        if (accessToken != null && Instant.now().isBefore(expiresAt.minusSeconds(30))) {
            return accessToken;
        }
        if (clientId.isBlank() || clientSecret.isBlank()) {
            throw new ServiceUnavailableException(
                    "Assessment service credentials are not configured");
        }
        try {
            ServiceTokenResponse response = userServiceClient.issueServiceToken(
                    new ServiceTokenRequest(clientId, clientSecret));
            if (response == null || response.accessToken() == null
                    || response.accessToken().isBlank() || response.expiresIn() <= 0) {
                throw new ServiceUnavailableException(
                        "User service returned an invalid service token");
            }
            accessToken = response.accessToken();
            expiresAt = Instant.now().plusSeconds(response.expiresIn());
            return accessToken;
        } catch (FeignException e) {
            throw new ServiceUnavailableException(
                    "User service could not issue an Assessment service token");
        }
    }
}
