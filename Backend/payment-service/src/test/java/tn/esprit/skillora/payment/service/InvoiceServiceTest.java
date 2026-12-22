package tn.esprit.skillora.payment.service;

import tn.esprit.skillora.payment.domain.Invoice;
import tn.esprit.skillora.payment.domain.InvoiceStatus;
import tn.esprit.skillora.payment.domain.Payment;
import tn.esprit.skillora.payment.dto.InvoiceResponse;
import tn.esprit.skillora.payment.dto.PageResponse;
import tn.esprit.skillora.payment.exception.ResourceNotFoundException;
import tn.esprit.skillora.payment.repository.InvoiceRepository;
import tn.esprit.skillora.payment.security.AuthUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceTest {

    @Mock
    private InvoiceRepository invoices;

    @Mock
    private InvoicePdfGenerator pdfGenerator;

    @InjectMocks
    private InvoiceService service;
    private final AuthUser owner = new AuthUser("u1", "alice@example.test", "STUDENT");

    @Test
    void getsInvoiceByIdAsMetadata() {
        Invoice invoice = invoice(12L, 7L);
        when(invoices.findById(12L)).thenReturn(Optional.of(invoice));

        InvoiceResponse response = service.getInvoice(12L, owner);

        assertEquals(12L, response.id());
        assertEquals(7L, response.paymentId());
        assertEquals("u1", response.studentId());
    }

    @Test
    void listsStudentInvoicesAsPage() {
        Invoice invoice = invoice(12L, 7L);
        var pageable = PageRequest.of(0, 20);
        when(invoices.findByStudentId("u1", pageable))
                .thenReturn(new PageImpl<>(List.of(invoice), pageable, 1));

        PageResponse<InvoiceResponse> response = service.search("u1", pageable);

        assertEquals(1, response.totalElements());
        assertEquals("INV-2026-000001", response.content().get(0).invoiceNumber());
        verify(invoices).findByStudentId("u1", pageable);
    }

    @Test
    void findsInvoiceByPaymentId() {
        Invoice invoice = invoice(12L, 7L);
        when(invoices.findByPaymentId(7L)).thenReturn(Optional.of(invoice));

        InvoiceResponse response = service.getInvoiceByPayment(7L, owner);

        assertEquals(12L, response.id());
        assertEquals(7L, response.paymentId());
    }

    @Test
    void missingInvoiceForPaymentReturnsNotFound() {
        when(invoices.findByPaymentId(7L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getInvoiceByPayment(7L, owner));
    }

    @Test
    void rejectsAnotherStudentsInvoice() {
        when(invoices.findById(12L)).thenReturn(Optional.of(invoice(12L, 7L)));

        assertThrows(AccessDeniedException.class, () -> service.getInvoice(12L,
                new AuthUser("u2", "bob@example.test", "STUDENT")));
    }

    @Test
    void adminCanListAllInvoicesWithoutStudentFilter() {
        var pageable = PageRequest.of(0, 20);
        when(invoices.findAll(pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        PageResponse<InvoiceResponse> response = service.search(null, pageable);

        assertEquals(0, response.totalElements());
        verify(invoices).findAll(pageable);
    }

    private Invoice invoice(Long invoiceId, Long paymentId) {
        Payment payment = new Payment();
        ReflectionTestUtils.setField(payment, "id", paymentId);

        Invoice invoice = new Invoice();
        ReflectionTestUtils.setField(invoice, "id", invoiceId);
        invoice.setInvoiceNumber("INV-2026-000001");
        invoice.setPayment(payment);
        invoice.setStudentId("u1");
        invoice.setDescription("Course: Java Basics");
        invoice.setAmount(new BigDecimal("49.99"));
        invoice.setCurrency("EUR");
        invoice.setStatus(InvoiceStatus.PAID);
        invoice.setIssueDate(Instant.parse("2026-12-03T10:00:00Z"));
        return invoice;
    }
}
