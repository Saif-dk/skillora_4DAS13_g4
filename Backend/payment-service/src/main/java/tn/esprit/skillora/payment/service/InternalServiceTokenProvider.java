package tn.esprit.skillora.payment.service;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tn.esprit.skillora.payment.client.ServiceTokenRequest;
import tn.esprit.skillora.payment.client.ServiceTokenResponse;
import tn.esprit.skillora.payment.client.UserServiceClient;
import tn.esprit.skillora.payment.exception.DependencyUnavailableException;

import java.time.Instant;

@Service
public class InternalServiceTokenProvider {

    private final UserServiceClient userServiceClient;
    private final String clientId;
    private final String clientSecret;

    private String accessToken;
    private Instant expiresAt = Instant.EPOCH;

    public InternalServiceTokenProvider(UserServiceClient userServiceClient,
                                        @Value("${app.service-token.client-id:}") String clientId,
                                        @Value("${app.service-token.client-secret:}") String clientSecret) {
        this.userServiceClient = userServiceClient;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    @CircuitBreaker(name = "user-service")
    public synchronized String getToken() {
        if (accessToken != null && Instant.now().isBefore(expiresAt.minusSeconds(30))) {
            return accessToken;
        }
        if (clientId.isBlank() || clientSecret.isBlank()) {
            throw new DependencyUnavailableException("Payment service credentials are not configured", null);
        }
        try {
            ServiceTokenResponse response = userServiceClient.issueServiceToken(
                    new ServiceTokenRequest(clientId, clientSecret));
            if (response == null || response.accessToken() == null || response.accessToken().isBlank()
                    || response.expiresIn() <= 0) {
                throw new DependencyUnavailableException("User service returned an invalid service token", null);
            }
            accessToken = response.accessToken();
            expiresAt = Instant.now().plusSeconds(response.expiresIn());
            return accessToken;
        } catch (FeignException exception) {
            throw new DependencyUnavailableException("User service cannot issue a service token", exception);
        }
    }
}
