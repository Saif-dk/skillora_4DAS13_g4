package tn.esprit.skillora.payment.service;

import tn.esprit.skillora.payment.domain.Invoice;
import tn.esprit.skillora.payment.domain.InvoiceStatus;
import tn.esprit.skillora.payment.domain.Payment;
import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.domain.Refund;
import tn.esprit.skillora.payment.domain.RefundStatus;
import tn.esprit.skillora.payment.dto.RefundRequest;
import tn.esprit.skillora.payment.dto.RefundResponse;
import tn.esprit.skillora.payment.exception.ConflictException;
import tn.esprit.skillora.payment.exception.PaymentProviderException;
import tn.esprit.skillora.payment.exception.ResourceNotFoundException;
import tn.esprit.skillora.payment.gateway.PaymentGateway;
import tn.esprit.skillora.payment.repository.InvoiceRepository;
import tn.esprit.skillora.payment.repository.PaymentRepository;
import tn.esprit.skillora.payment.repository.RefundRepository;
import tn.esprit.skillora.payment.messaging.PaymentEventData;
import tn.esprit.skillora.payment.security.AuthUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefundServiceTest {

    @Mock PaymentRepository payments;
    @Mock RefundRepository refunds;
    @Mock InvoiceRepository invoices;
    @Mock PaymentGateway gateway;
    @Mock PaymentEventOutbox eventOutbox;
    @InjectMocks RefundService service;

    private Payment payment(PaymentStatus status) {
        Payment payment = new Payment();
        ReflectionTestUtils.setField(payment, "id", 1L);
        payment.setStudentId("u1");
        payment.setCourseId("5");
        payment.setAmount(new BigDecimal("100.00"));
        payment.setCurrency("EUR");
        payment.setTransactionReference("REF");
        payment.setStatus(status);
        return payment;
    }

    private Refund requestedRefund(Payment payment, BigDecimal amount) {
        Refund refund = new Refund();
        ReflectionTestUtils.setField(refund, "id", 10L);
        refund.setPayment(payment);
        refund.setAmount(amount);
        refund.setReason("Course not as described");
        refund.setRequestedBy("u1");
        refund.setRequestedAt(Instant.parse("2026-12-03T10:00:00Z"));
        refund.setStatus(RefundStatus.REQUESTED);
        return refund;
    }

    private AuthUser student() {
        return new AuthUser("u1", "student@example.test", "STUDENT");
    }

    @Test
    void createsRefundRequestWithoutCallingProvider() {
        Payment payment = payment(PaymentStatus.SUCCESS);
        when(payments.findByIdForUpdate(1L)).thenReturn(Optional.of(payment));
        when(refunds.sumAmountByPaymentAndStatus(1L, RefundStatus.REQUESTED)).thenReturn(BigDecimal.ZERO);
        when(refunds.save(any(Refund.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RefundResponse response = service.createRequest(
                1L, new RefundRequest(new BigDecimal("40.00"), "Course not as described"), student());

        assertEquals(RefundStatus.REQUESTED, response.status());
        assertEquals("u1", response.requestedBy());
        assertEquals(new BigDecimal("40.00"), response.amount());
        verifyNoInteractions(gateway);
    }

    @Test
    void refundRequestReservesRemainingAmountAndDefaultsToAvailableBalance() {
        Payment payment = payment(PaymentStatus.SUCCESS);
        when(payments.findByIdForUpdate(1L)).thenReturn(Optional.of(payment));
        when(refunds.sumAmountByPaymentAndStatus(1L, RefundStatus.REQUESTED))
                .thenReturn(new BigDecimal("25.00"));
        when(refunds.save(any(Refund.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RefundResponse response = service.createRequest(
                1L, new RefundRequest(null, "Refund remaining amount"), student());

        assertEquals(new BigDecimal("75.00"), response.amount());
        assertEquals(RefundStatus.REQUESTED, response.status());
    }

    @Test
    void studentCannotRequestRefundForAnotherUsersPayment() {
        Payment payment = payment(PaymentStatus.SUCCESS);
        payment.setStudentId("another-user");
        when(payments.findByIdForUpdate(1L)).thenReturn(Optional.of(payment));

        assertThrows(AccessDeniedException.class, () -> service.createRequest(
                1L, new RefundRequest(null, "Refund"), student()));
        verifyNoInteractions(gateway);
    }

    @Test
    void rejectsRequestsThatExceedUnreservedBalance() {
        Payment payment = payment(PaymentStatus.SUCCESS);
        when(payments.findByIdForUpdate(1L)).thenReturn(Optional.of(payment));
        when(refunds.sumAmountByPaymentAndStatus(1L, RefundStatus.REQUESTED))
                .thenReturn(new BigDecimal("70.00"));

        assertThrows(ConflictException.class, () -> service.createRequest(
                1L, new RefundRequest(new BigDecimal("40.00"), "Refund"), student()));
        verifyNoInteractions(gateway);
    }

    @Test
    void approvalCompletesRefundAndUpdatesPayment() {
        Payment payment = payment(PaymentStatus.SUCCESS);
        Refund refund = requestedRefund(payment, new BigDecimal("40.00"));
        when(refunds.findById(10L)).thenReturn(Optional.of(refund));
        when(payments.findByIdForUpdate(1L)).thenReturn(Optional.of(payment));
        when(refunds.findByIdForUpdate(10L)).thenReturn(Optional.of(refund));
        when(refunds.sumAmountByPaymentAndStatus(1L, RefundStatus.REQUESTED))
                .thenReturn(new BigDecimal("40.00"));
        when(refunds.save(any(Refund.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RefundResponse response = service.approve(10L, "admin-1");

        assertEquals(RefundStatus.COMPLETED, response.status());
        assertEquals("admin-1", response.decidedBy());
        assertEquals(PaymentStatus.PARTIALLY_REFUNDED, payment.getStatus());
        assertEquals(0, new BigDecimal("40.00").compareTo(payment.getRefundedAmount()));
        verify(gateway).refund(eq("REF"), eq("refund:10"), anyString(),
                eq(new BigDecimal("40.00")), eq("EUR"));
        verify(eventOutbox).enqueue(
                eq("PaymentRefunded"), eq("payment.refunded"),
                any(PaymentEventData.PaymentRefunded.class), anyString());
    }

    @Test
    void fullApprovalMarksInvoiceRefunded() {
        Payment payment = payment(PaymentStatus.SUCCESS);
        Refund refund = requestedRefund(payment, new BigDecimal("100.00"));
        Invoice invoice = new Invoice();
        invoice.setStatus(InvoiceStatus.PAID);
        when(refunds.findById(10L)).thenReturn(Optional.of(refund));
        when(payments.findByIdForUpdate(1L)).thenReturn(Optional.of(payment));
        when(refunds.findByIdForUpdate(10L)).thenReturn(Optional.of(refund));
        when(refunds.sumAmountByPaymentAndStatus(1L, RefundStatus.REQUESTED))
                .thenReturn(new BigDecimal("100.00"));
        when(refunds.save(any(Refund.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(invoices.findByPaymentId(1L)).thenReturn(Optional.of(invoice));

        service.approve(10L, "admin-1");

        assertEquals(PaymentStatus.REFUNDED, payment.getStatus());
        assertEquals(InvoiceStatus.REFUNDED, invoice.getStatus());
    }

    @Test
    void providerFailureIsRecordedWithoutChangingPayment() {
        Payment payment = payment(PaymentStatus.SUCCESS);
        Refund refund = requestedRefund(payment, new BigDecimal("40.00"));
        when(refunds.findById(10L)).thenReturn(Optional.of(refund));
        when(payments.findByIdForUpdate(1L)).thenReturn(Optional.of(payment));
        when(refunds.findByIdForUpdate(10L)).thenReturn(Optional.of(refund));
        when(refunds.sumAmountByPaymentAndStatus(1L, RefundStatus.REQUESTED))
                .thenReturn(new BigDecimal("40.00"));
        when(refunds.save(any(Refund.class))).thenAnswer(invocation -> invocation.getArgument(0));
        doThrow(new PaymentProviderException("provider unavailable"))
                .when(gateway).refund(eq("REF"), eq("refund:10"), anyString(),
                        eq(new BigDecimal("40.00")), eq("EUR"));

        RefundResponse response = service.approve(10L, "admin-1");

        assertEquals(RefundStatus.FAILED, response.status());
        assertEquals(PaymentStatus.SUCCESS, payment.getStatus());
        assertEquals(BigDecimal.ZERO, payment.getRefundedAmount());
    }

    @Test
    void rejectionRecordsAdminAndReasonWithoutCallingProvider() {
        Payment payment = payment(PaymentStatus.SUCCESS);
        Refund refund = requestedRefund(payment, new BigDecimal("40.00"));
        when(refunds.findById(10L)).thenReturn(Optional.of(refund));
        when(payments.findByIdForUpdate(1L)).thenReturn(Optional.of(payment));
        when(refunds.findByIdForUpdate(10L)).thenReturn(Optional.of(refund));
        when(refunds.save(any(Refund.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RefundResponse response = service.reject(10L, "admin-1", "Outside refund period");

        assertEquals(RefundStatus.REJECTED, response.status());
        assertEquals("admin-1", response.decidedBy());
        assertEquals("Outside refund period", response.decisionReason());
        verifyNoInteractions(gateway);
    }

    @Test
    void cannotDecideTheSameRequestTwice() {
        Payment payment = payment(PaymentStatus.SUCCESS);
        Refund refund = requestedRefund(payment, new BigDecimal("40.00"));
        refund.setStatus(RefundStatus.REJECTED);
        when(refunds.findById(10L)).thenReturn(Optional.of(refund));
        when(payments.findByIdForUpdate(1L)).thenReturn(Optional.of(payment));
        when(refunds.findByIdForUpdate(10L)).thenReturn(Optional.of(refund));

        assertThrows(ConflictException.class, () -> service.approve(10L, "admin-1"));
        verifyNoInteractions(gateway);
    }

    @Test
    void unknownRefundRequestIsNotFound() {
        when(refunds.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.approve(99L, "admin-1"));
        verifyNoInteractions(gateway);
    }
}
