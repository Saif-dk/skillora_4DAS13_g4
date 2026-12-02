package tn.esprit.skillora.payment.service;

import tn.esprit.skillora.payment.config.PaymentProperties;
import tn.esprit.skillora.payment.domain.Invoice;
import tn.esprit.skillora.payment.domain.Payment;
import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.dto.InitiatePaymentRequest;
import tn.esprit.skillora.payment.dto.PageResponse;
import tn.esprit.skillora.payment.dto.PaymentResponse;
import tn.esprit.skillora.payment.dto.PaymentStatusResponse;
import tn.esprit.skillora.payment.exception.ConflictException;
import tn.esprit.skillora.payment.exception.PaymentProviderException;
import tn.esprit.skillora.payment.exception.ResourceNotFoundException;
import tn.esprit.skillora.payment.gateway.ChargeRequest;
import tn.esprit.skillora.payment.gateway.ChargeSession;
import tn.esprit.skillora.payment.gateway.PaymentGateway;
import tn.esprit.skillora.payment.repository.InvoiceRepository;
import tn.esprit.skillora.payment.repository.PaymentRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class PaymentService {

    /** Statuses that mean "the student already has (or is about to have) this course". */
    static final Set<PaymentStatus> LIVE_STATUSES =
            EnumSet.of(PaymentStatus.PENDING, PaymentStatus.SUCCESS, PaymentStatus.PARTIALLY_REFUNDED);

    private final PaymentRepository payments;
    private final InvoiceRepository invoices;
    private final PaymentGateway gateway;
    private final PaymentSettlementService settlement;
    private final PaymentProperties properties;

    public PaymentService(PaymentRepository payments, InvoiceRepository invoices, PaymentGateway gateway,
                          PaymentSettlementService settlement, PaymentProperties properties) {
        this.payments = payments;
        this.invoices = invoices;
        this.gateway = gateway;
        this.settlement = settlement;
        this.properties = properties;
    }

    /**
     * Starts a payment. Deliberately NOT @Transactional: no DB transaction is held open
     * while we wait for the payment provider (remote call).
     */
    public PaymentResponse initiate(InitiatePaymentRequest request) {
        // business rule: no second live payment for the same course
        if (payments.existsByStudentIdAndCourseIdAndStatusIn(request.studentId(), request.courseId(), LIVE_STATUSES)) {
            throw new ConflictException("This student already has a pending or completed payment for this course");
        }

        Payment payment = new Payment();
        payment.setStudentId(request.studentId());
        payment.setStudentName(request.studentName());
        payment.setCourseId(request.courseId());
        payment.setCourseTitle(request.courseTitle());
        payment.setEnrollmentId(request.enrollmentId());
        payment.setAmount(request.amount().setScale(2, RoundingMode.HALF_UP));
        payment.setCurrency(request.currency() == null || request.currency().isBlank()
                ? properties.getCurrency()
                : request.currency().toUpperCase(Locale.ROOT));
        payment.setPaymentMethod(request.paymentMethod());
        payment.setStatus(PaymentStatus.PENDING);

        try {
            payment = payments.saveAndFlush(payment);   // the partial unique index also guards concurrent requests
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("This student already has a pending or completed payment for this course");
        }

        // open the payment at the provider
        String label = request.courseTitle() != null && !request.courseTitle().isBlank()
                ? request.courseTitle() : "course #" + request.courseId();
        ChargeSession session;
        try {
            session = gateway.createCharge(new ChargeRequest(payment.getId(), payment.getAmount(),
                    payment.getCurrency(), "Course: " + label, request.paymentMethod()));
        } catch (RuntimeException e) {
            settlement.markFailed(payment.getId(), "Provider error: " + e.getMessage());
            if (e instanceof PaymentProviderException) {
                throw e;
            }
            throw new PaymentProviderException("Payment provider error", e);
        }

        payment.setTransactionReference(session.transactionReference());
        payment = payments.save(payment);
        return PaymentResponse.of(payment, null, session.checkoutUrl());
    }

    @Transactional(readOnly = true)
    public PaymentStatusResponse getStatus(Long paymentId) {
        Payment payment = find(paymentId);
        return new PaymentStatusResponse(payment.getId(), payment.getStatus(), payment.getUpdatedAt());
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPayment(Long paymentId) {
        Payment payment = find(paymentId);
        Long invoiceId = invoices.findByPaymentId(paymentId).map(Invoice::getId).orElse(null);
        return PaymentResponse.of(payment, invoiceId, null);
    }

    /** Payment list / history / follow-up, optionally filtered by status and by student. */
    @Transactional(readOnly = true)
    public PageResponse<PaymentResponse> search(PaymentStatus status, String studentId, Pageable pageable) {
        Specification<Payment> spec = (root, query, cb) -> cb.conjunction();
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (studentId != null && !studentId.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("studentId"), studentId));
        }
        return toPage(payments.findAll(spec, pageable));
    }

    private Payment find(Long paymentId) {
        return payments.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment " + paymentId + " not found"));
    }

    private PageResponse<PaymentResponse> toPage(Page<Payment> page) {
        List<Long> ids = page.getContent().stream().map(Payment::getId).toList();
        Map<Long, Long> invoiceIdByPayment = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Invoice invoice : invoices.findByPaymentIdIn(ids)) {
                invoiceIdByPayment.put(invoice.getPayment().getId(), invoice.getId());
            }
        }
        return PageResponse.of(page, p -> PaymentResponse.of(p, invoiceIdByPayment.get(p.getId()), null));
    }
}
