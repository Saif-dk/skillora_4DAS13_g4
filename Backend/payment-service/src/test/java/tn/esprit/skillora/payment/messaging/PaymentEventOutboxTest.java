package tn.esprit.skillora.payment.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tn.esprit.skillora.payment.domain.OutboxEvent;
import tn.esprit.skillora.payment.repository.OutboxEventRepository;
import tn.esprit.skillora.payment.service.PaymentEventOutbox;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class PaymentEventOutboxTest {

    @Test
    void storesTheVersionedEnvelopeAndRoutingKeyInTheOutbox() throws Exception {
        OutboxEventRepository repository = mock(OutboxEventRepository.class);
        PaymentEventOutbox outbox = new PaymentEventOutbox(repository, new ObjectMapper().findAndRegisterModules());
        PaymentEventData.PaymentSucceeded data = new PaymentEventData.PaymentSucceeded(
                "12", "student-1", "5", "20", new BigDecimal("49.99"), "EUR");

        UUID eventId = outbox.enqueue("PaymentSucceeded", "payment.succeeded", data);

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(repository).save(captor.capture());
        OutboxEvent saved = captor.getValue();
        JsonNode envelope = new ObjectMapper().readTree(saved.getPayload());
        assertEquals(eventId, saved.getId());
        assertEquals(eventId.toString(), envelope.path("eventId").asText());
        assertEquals("PaymentSucceeded", envelope.path("eventType").asText());
        assertEquals(1, envelope.path("eventVersion").asInt());
        assertEquals("skillora-payment-service", envelope.path("producer").asText());
        assertNotNull(envelope.path("correlationId").asText());
        assertEquals("payment.succeeded", saved.getRoutingKey());
        assertEquals("12", envelope.path("data").path("paymentId").asText());
        assertEquals("student-1", envelope.path("data").path("studentId").asText());
    }
}
