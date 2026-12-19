package tn.esprit.skillora.payment.dto;

import tn.esprit.skillora.payment.domain.PaymentStatus;

import java.math.BigDecimal;

public record PaymentOwnershipResponse(
        boolean exists,
        boolean ownedByUser,
        PaymentStatus status,
        BigDecimal amount
) {
}
