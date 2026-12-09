package tn.esprit.skillora.payment.client;

import java.math.BigDecimal;

public record CourseInfo(Long id, String title, String status, BigDecimal price) {
}
