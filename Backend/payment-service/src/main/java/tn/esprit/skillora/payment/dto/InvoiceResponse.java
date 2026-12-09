package tn.esprit.skillora.payment.dto;

import tn.esprit.skillora.payment.domain.Invoice;
import tn.esprit.skillora.payment.domain.InvoiceStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record InvoiceResponse(
        Long id,
        String invoiceNumber,
        Long paymentId,
        String studentId,
        String description,
        BigDecimal amount,
        String currency,
        InvoiceStatus status,
        Instant issueDate) {

    public static InvoiceResponse of(Invoice invoice) {
        return new InvoiceResponse(
                invoice.getId(),
                invoice.getInvoiceNumber(),
                invoice.getPayment().getId(),
                invoice.getStudentId(),
                invoice.getDescription(),
                invoice.getAmount(),
                invoice.getCurrency(),
                invoice.getStatus(),
                invoice.getIssueDate()
        );
    }
}
