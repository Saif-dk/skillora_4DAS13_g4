package tn.esprit.skillora.payment.service;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import tn.esprit.skillora.payment.client.CourseInfo;
import tn.esprit.skillora.payment.config.PaymentProperties;
import tn.esprit.skillora.payment.domain.Invoice;
import tn.esprit.skillora.payment.domain.Payment;
import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.dto.InitiatePaymentRequest;
import tn.esprit.skillora.payment.dto.PageResponse;
import tn.esprit.skillora.payment.dto.PaymentResponse;
import tn.esprit.skillora.payment.dto.PaymentStatusResponse;
import tn.esprit.skillora.payment.dto.PaymentOwnershipResponse;
import tn.esprit.skillora.payment.exception.ConflictException;
import tn.esprit.skillora.payment.exception.BadRequestException;
import tn.esprit.skillora.payment.exception.DependencyUnavailableException;
import tn.esprit.skillora.payment.exception.PaymentProviderException;
import tn.esprit.skillora.payment.exception.ResourceNotFoundException;
import tn.esprit.skillora.payment.gateway.ChargeRequest;
import tn.esprit.skillora.payment.gateway.ChargeSession;
import tn.esprit.skillora.payment.gateway.PaymentGateway;
import tn.esprit.skillora.payment.repository.InvoiceRepository;
import tn.esprit.skillora.payment.repository.PaymentRepository;
import tn.esprit.skillora.payment.security.AuthUser;
import tn.esprit.skillora.payment.security.CorrelationIdContext;
import tn.esprit.skillora.payment.security.PaymentAccessPolicy;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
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
    private final CourseCommunicationService courseCommunication;
    private final ClassroomCommunicationService classroomCommunication;

    public PaymentService(PaymentRepository payments, InvoiceRepository invoices, PaymentGateway gateway,
                          PaymentSettlementService settlement, PaymentProperties properties,
                          CourseCommunicationService courseCommunication,
                          ClassroomCommunicationService classroomCommunication) {
        this.payments = payments;
        this.invoices = invoices;
        this.gateway = gateway;
        this.settlement = settlement;
        this.properties = properties;
        this.courseCommunication = courseCommunication;
        this.classroomCommunication = classroomCommunication;
    }

    /**
     * Starts a payment. Deliberately NOT @Transactional: no DB transaction is held open
     * while we wait for the payment provider (remote call).
     */
    public PaymentResponse initiate(InitiatePaymentRequest request, AuthUser requester, String idempotencyKey) {
        PaymentAccessPolicy.requireOwnerOrAdmin(request.studentId(), requester,
                "You can only initiate payments for yourself");
        validateIdempotencyKey(idempotencyKey);
        String fingerprint = fingerprint(request);
        Payment existing = payments.findByStudentIdAndIdempotencyKey(request.studentId(), idempotencyKey)
                .orElse(null);
        if (existing != null) {
            return replay(existing, fingerprint, request);
        }

        verifyEnrollment(request.enrollmentId(), request.studentId(),
                request.courseId());
        CourseInfo course = validatePurchasableCourse(request.courseId());
        String currency = request.currency() == null || request.currency().isBlank()
                ? properties.getCurrency()
                : request.currency().toUpperCase(Locale.ROOT);
        if (course.price() == null || request.amount().compareTo(course.price()) != 0) {
            throw new ConflictException("Payment amount does not match the current course price");
        }
        if (course.currency() != null && !currency.equalsIgnoreCase(course.currency())) {
            throw new ConflictException("Payment currency does not match the course currency");
        }
        // business rule: no second live payment for the same course
        if (payments.existsByStudentIdAndCourseIdAndStatusIn(request.studentId(), request.courseId(), LIVE_STATUSES)) {
            throw new ConflictException("This student already has a pending or completed payment for this course");
        }

        Payment payment = new Payment();
        payment.setStudentId(request.studentId());
        payment.setStudentName(request.studentName());
        payment.setCourseId(request.courseId());
        payment.setCourseTitle(course.title());
        payment.setEnrollmentId(request.enrollmentId());
        payment.setIdempotencyKey(idempotencyKey);
        payment.setRequestFingerprint(fingerprint);
        payment.setAmount(request.amount().setScale(2, RoundingMode.HALF_UP));
        payment.setCurrency(currency);
        payment.setPaymentMethod(request.paymentMethod());
        payment.setStatus(PaymentStatus.PENDING);

        try {
            payment = payments.saveAndFlush(payment);   // the partial unique index also guards concurrent requests
        } catch (DataIntegrityViolationException e) {
            Payment idempotent = payments.findByStudentIdAndIdempotencyKey(request.studentId(), idempotencyKey)
                    .orElse(null);
            if (idempotent != null) {
                return replay(idempotent, fingerprint, request);
            }
            throw new ConflictException("This student already has a pending or completed payment for this course");
        }

        return createProviderCheckout(payment);
    }

    private PaymentResponse createProviderCheckout(Payment payment) {
        // open the payment at the provider
        String label = payment.getCourseTitle() != null && !payment.getCourseTitle().isBlank()
                ? payment.getCourseTitle() : "course #" + payment.getCourseId();
        ChargeSession session;
        try {
            session = gateway.createCharge(new ChargeRequest(payment.getId(),
                    "payment:" + payment.getId() + ":charge", CorrelationIdContext.currentOrNew(),
                    payment.getAmount(),
                    payment.getCurrency(), "Course: " + label, payment.getPaymentMethod()));
        } catch (RuntimeException e) {
            settlement.markFailed(payment.getId(), "Provider error: " + e.getMessage(), "PROVIDER_ERROR");
            if (e instanceof PaymentProviderException) {
                throw e;
            }
            throw new PaymentProviderException("Payment provider error", e);
        }

        payment.setTransactionReference(session.transactionReference());
        payment.setCheckoutUrl(session.checkoutUrl());
        payment = payments.save(payment);
        return PaymentResponse.of(payment, null, session.checkoutUrl());
    }

    private PaymentResponse replay(Payment payment, String fingerprint, InitiatePaymentRequest request) {
        if (!fingerprint.equals(payment.getRequestFingerprint())) {
            throw new ConflictException("Idempotency-Key was already used with a different payment request");
        }
        if (payment.getStatus() == PaymentStatus.FAILED) {
            throw new ConflictException("This idempotent payment attempt failed; use a new Idempotency-Key");
        }
        if (payment.getCheckoutUrl() != null) {
            return PaymentResponse.of(payment, null, payment.getCheckoutUrl());
        }
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new ConflictException("This payment request is already being processed");
        }
        return createProviderCheckout(payment);
    }

    private static void validateIdempotencyKey(String key) {
        if (key == null || key.isBlank() || key.length() > 128
                || !key.matches("[A-Za-z0-9._:-]+")) {
            throw new BadRequestException("Idempotency-Key must contain 1 to 128 safe characters");
        }
    }

    private static String fingerprint(InitiatePaymentRequest request) {
        String normalized = String.join("\u0000",
                request.studentId(),
                request.studentName() == null ? "" : request.studentName(),
                String.valueOf(request.courseId()),
                String.valueOf(request.enrollmentId()),
                request.amount().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                request.currency() == null || request.currency().isBlank()
                        ? ""
                        : request.currency().toUpperCase(Locale.ROOT),
                request.paymentMethod().name());
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(normalized.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    @Transactional(readOnly = true)
    public PaymentStatusResponse getStatus(Long paymentId, AuthUser requester) {
        Payment payment = findAndAuthorize(paymentId, requester);
        return new PaymentStatusResponse(payment.getId(), payment.getStatus(), payment.getUpdatedAt());
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPayment(Long paymentId, AuthUser requester) {
        Payment payment = findAndAuthorize(paymentId, requester);
        Long invoiceId = invoices.findByPaymentId(paymentId).map(Invoice::getId).orElse(null);
        return PaymentResponse.of(payment, invoiceId, null);
    }

    @Transactional(readOnly = true)
    public PaymentOwnershipResponse getOwnership(Long paymentId, String userId) {
        return payments.findById(paymentId)
                .map(payment -> new PaymentOwnershipResponse(
                        true,
                        payment.getStudentId().equals(userId),
                        payment.getStatus(),
                        payment.getAmount()))
                .orElseGet(() -> new PaymentOwnershipResponse(false, false, null, null));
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

    private CourseInfo getPurchasableCourse(String courseId) {
        try {
            return courseCommunication.getCourse(courseId);
        } catch (CallNotPermittedException exception) {
            throw new DependencyUnavailableException("Course service circuit is open", exception);
        }
    }

    private void verifyEnrollment(String enrollmentId, String studentId, String courseId) {
        try {
            classroomCommunication.checkEnrollment(enrollmentId, studentId, courseId);
        } catch (CallNotPermittedException exception) {
            throw new DependencyUnavailableException("Classroom service circuit is open", exception);
        }
    }

    private CourseInfo validatePurchasableCourse(String courseId) {
        CourseInfo course = getPurchasableCourse(courseId);
        if (course == null || course.id() == null || !courseId.equals(course.id())) {
            throw new DependencyUnavailableException("Course service returned an inconsistent course response", null);
        }
        if (!"PUBLISHED".equalsIgnoreCase(course.status())) {
            throw new ConflictException("Only published courses can be purchased");
        }
        return course;
    }

    private Payment findAndAuthorize(Long paymentId, AuthUser requester) {
        Payment payment = find(paymentId);
        PaymentAccessPolicy.requireOwnerOrAdmin(payment.getStudentId(), requester,
                "You can only view your own payment");
        return payment;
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
