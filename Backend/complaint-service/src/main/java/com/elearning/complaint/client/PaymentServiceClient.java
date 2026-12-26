
package com.elearning.complaint.client;

import com.elearning.complaint.dto.PaymentOwnershipResponse;
import com.elearning.complaint.exception.DependencyUnavailableException;
import com.elearning.complaint.exception.ResourceNotFoundException;
import com.elearning.complaint.service.InternalServiceTokenProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
@Component
public class PaymentServiceClient {

    private final RestClient restClient;
    private final String paymentServiceUrl;
    private final InternalServiceTokenProvider tokenProvider;

    public PaymentServiceClient(
            RestClient.Builder builder,
            @Value("${app.payment-service.base-url}") String paymentServiceUrl,
            InternalServiceTokenProvider tokenProvider
    ) {
        this.restClient = builder.build();
        this.paymentServiceUrl = paymentServiceUrl;
        this.tokenProvider = tokenProvider;
    }

    public void validatePayment(Long paymentId, String requesterId) {
        String token = tokenProvider.getToken();

        try {
            PaymentOwnershipResponse response = restClient.get()
                    .uri(
                            paymentServiceUrl
                                    + "/api/v1/internal/payments/{paymentId}/ownership?userId={userId}",
                            paymentId,
                            requesterId
                    )
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .body(PaymentOwnershipResponse.class);

            if (response == null
                    || !response.exists()
                    || !response.ownedByUser()) {
                throw new ResourceNotFoundException(
                        "Paiement introuvable : " + paymentId
                );
            }

        } catch (ResourceNotFoundException exception) {
            throw exception;

        } catch (RestClientResponseException exception) {
            throw new DependencyUnavailableException(
                    "Payment Service returned HTTP "
                            + exception.getStatusCode().value()
                            + ": "
                            + exception.getResponseBodyAsString(),
                    exception
            );

        } catch (RestClientException exception) {
            throw new DependencyUnavailableException(
                    "Cannot connect to Payment Service: " + exception.getMessage(),
                    exception
            );
        }
    }
}
