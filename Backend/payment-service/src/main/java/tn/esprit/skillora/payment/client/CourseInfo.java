package tn.esprit.skillora.payment.client;

import java.math.BigDecimal;

public record CourseInfo(String id, String title, String status, BigDecimal price, String currency) {
}
