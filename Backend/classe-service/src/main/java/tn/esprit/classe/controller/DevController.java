package tn.esprit.classe.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.classe.dto.EventEnvelope;
import tn.esprit.classe.service.PaymentEventService;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/internal/dev")
@Profile("dev")
@RequiredArgsConstructor
public class DevController {

    private final PaymentEventService paymentEventService;

    @PostMapping("/simulate-payment/{enrollmentId}")
    ResponseEntity<Map<String, Object>> simulatePayment(@PathVariable Long enrollmentId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("paymentId", "payment-" + UUID.randomUUID());
        data.put("enrollmentId", String.valueOf(enrollmentId));
        data.put("studentId", "dev-student");
        data.put("amount", "150.00");
        data.put("currency", "EUR");


        EventEnvelope event = new EventEnvelope();
        event.setEventId("event-" + UUID.randomUUID());
        event.setEventType("PaymentSucceeded");
        event.setEventVersion(1);
        event.setOccurredAt(Instant.now().toString());
        event.setProducer("dev");
        event.setCorrelationId(event.getEventId());
        event.setData(data);

        paymentEventService.handlePaymentSucceeded(event);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("processed", true);
        body.put("eventId", event.getEventId());
        body.put("enrollmentId", enrollmentId);
        return ResponseEntity.ok(body);
    }
}
