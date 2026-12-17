package tn.esprit.skillora.payment.service;

import feign.FeignException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.skillora.payment.client.ClasseClient;
import tn.esprit.skillora.payment.client.CourseClient;
import tn.esprit.skillora.payment.client.CourseDto;
import tn.esprit.skillora.payment.client.EligibilityDto;
import tn.esprit.skillora.payment.client.UserClient;
import tn.esprit.skillora.payment.client.UserSummaryDto;
import tn.esprit.skillora.payment.config.PaymentProperties;
import tn.esprit.skillora.payment.domain.Invoice;
import tn.esprit.skillora.payment.domain.Payment;
import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.dto.InitiatePaymentRequest;
import tn.esprit.skillora.payment.dto.PageResponse;
import tn.esprit.skillora.payment.dto.PaymentResponse;
import tn.esprit.skillora.payment.dto.PaymentStatusResponse;
import tn.esprit.skillora.payment.exception.BadRequestException;
import tn.esprit.skillora.payment.exception.ConflictException;
import tn.esprit.skillora.payment.exception.ForbiddenOperationException;
import tn.esprit.skillora.payment.exception.PaymentProviderException;
import tn.esprit.skillora.payment.exception.ResourceNotFoundException;
import tn.esprit.skillora.payment.exception.ServiceUnavailableException;
import tn.esprit.skillora.payment.gateway.ChargeRequest;
import tn.esprit.skillora.payment.gateway.ChargeSession;
import tn.esprit.skillora.payment.gateway.PaymentGateway;
import tn.esprit.skillora.payment.repository.InvoiceRepository;
import tn.esprit.skillora.payment.repository.PaymentRepository;

import java.math.BigDecimal;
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
    private final UserClient userClient;
    private final CourseClient courseClient;
    private final ClasseClient classeClient;

    @Value("${services.user.check-enabled:true}")
    private boolean userCheckEnabled = true;

    @Value("${services.course.check-enabled:true}")
    private boolean courseCheckEnabled = true;

    @Value("${services.classe.check-enabled:true}")
    private boolean classeCheckEnabled = true;

    @Autowired
    public PaymentService(PaymentRepository payments,
                          InvoiceRepository invoices,
                          PaymentGateway gateway,
                          PaymentSettlementService settlement,
                          PaymentProperties properties,
                          UserClient userClient,
                          CourseClient courseClient,
                          ClasseClient classeClient) {
        this.payments = payments;
        this.invoices = invoices;
        this.gateway = gateway;
        this.settlement = settlement;
        this.properties = properties;
        this.userClient = userClient;
        this.courseClient = courseClient;
        this.classeClient = classeClient;
    }

    /**
     * Starts a payment. Deliberately NOT @Transactional: no DB transaction is held open
     * while we wait for the payment provider (remote call).
     */
    public PaymentResponse initiate(InitiatePaymentRequest request) {
        verifyUserActive(request.studentId());

        if (request.classId() != null) {
            verifyClassEligibility(request.classId(), request.studentId());
        }

        CourseDto course = fetchCourse(request.courseId());
        BigDecimal officialAmount = resolveOfficialAmount(request, course);
        String resolvedCourseTitle = (course != null && course.title() != null && !course.title().isBlank())
                ? course.title()
                : request.courseTitle();

        // business rule: no second live payment for the same course
        if (payments.existsByStudentIdAndCourseIdAndStatusIn(request.studentId(), request.courseId(), LIVE_STATUSES)) {
            throw new ConflictException("This student already has a pending or completed payment for this course");
        }

        Payment payment = new Payment();
        payment.setStudentId(request.studentId());
        payment.setStudentName(request.studentName());
        payment.setCourseId(request.courseId());
        payment.setCourseTitle(resolvedCourseTitle);
        payment.setEnrollmentId(request.enrollmentId());
        payment.setAmount(officialAmount);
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
        String label = resolvedCourseTitle != null && !resolvedCourseTitle.isBlank()
                ? resolvedCourseTitle : "course #" + request.courseId();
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

    private void verifyUserActive(String studentId) {
        if (!userCheckEnabled || userClient == null) {
            return;
        }
        try {
            UserSummaryDto user = userClient.getSummary(studentId);
            if (user == null) {
                throw new ServiceUnavailableException("Service utilisateur temporairement indisponible");
            }
            if (!"ACTIVE".equalsIgnoreCase(user.status())) {
                throw new ForbiddenOperationException("Compte désactivé");
            }
        } catch (FeignException exception) {
            if (exception.status() == 404) {
                throw new ResourceNotFoundException("Utilisateur introuvable");
            }
            if (exception.status() == 403) {
                throw new ForbiddenOperationException("Compte désactivé");
            }
            throw new ServiceUnavailableException("Service utilisateur temporairement indisponible");
        } catch (ForbiddenOperationException | ResourceNotFoundException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ServiceUnavailableException("Service utilisateur temporairement indisponible");
        }
    }

    private void verifyClassEligibility(Long classId, String studentId) {
        if (!classeCheckEnabled || classeClient == null) {
            return;
        }
        try {
            EligibilityDto eligibility = classeClient.checkEligibility(classId, studentId);
            if (eligibility == null
                    || (!eligibility.eligible() && !"PENDING_PAYMENT".equalsIgnoreCase(eligibility.enrollmentStatus()))) {
                throw new ConflictException("L'étudiant n'est pas éligible pour cette classe");
            }
        } catch (FeignException exception) {
            if (exception.status() == 404) {
                throw new ResourceNotFoundException("Classe introuvable");
            }
            if (exception.status() == 409) {
                throw new ConflictException("L'étudiant n'est pas éligible pour cette classe");
            }
            throw new ServiceUnavailableException("Service classe temporairement indisponible");
        } catch (ConflictException | ResourceNotFoundException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ServiceUnavailableException("Service classe temporairement indisponible");
        }
    }

    private CourseDto fetchCourse(Long courseId) {
        if (!courseCheckEnabled || courseClient == null) {
            return null;
        }
        try {
            CourseDto course = courseClient.getCourseById(courseId);
            if (course == null) {
                throw new ServiceUnavailableException("Service cours temporairement indisponible");
            }
            return course;
        } catch (FeignException exception) {
            if (exception.status() == 404) {
                throw new ResourceNotFoundException("Cours introuvable");
            }
            if (exception.status() == 403) {
                throw new ForbiddenOperationException("Accès au cours refusé");
            }
            throw new ServiceUnavailableException("Service cours temporairement indisponible");
        } catch (ForbiddenOperationException | ResourceNotFoundException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ServiceUnavailableException("Service cours temporairement indisponible");
        }
    }

    private BigDecimal resolveOfficialAmount(InitiatePaymentRequest request, CourseDto course) {
        if (course != null) {
            if (course.price() == null || course.price().signum() <= 0) {
                throw new BadRequestException("Le prix officiel du cours est invalide");
            }
            return course.price().setScale(2, RoundingMode.HALF_UP);
        }
        if (request.amount() == null || request.amount().signum() <= 0) {
            throw new BadRequestException("Payment amount is required");
        }
        return request.amount().setScale(2, RoundingMode.HALF_UP);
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
