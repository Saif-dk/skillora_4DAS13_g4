
package com.elearning.complaint.dto;

import java.math.BigDecimal;

public record PaymentOwnershipResponse(
        boolean exists,
        boolean ownedByUser,
        String status,
        BigDecimal amount
) {
}
