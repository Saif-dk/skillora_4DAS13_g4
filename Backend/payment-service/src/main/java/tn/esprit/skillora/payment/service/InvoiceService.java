package tn.esprit.skillora.payment.service;

import tn.esprit.skillora.payment.domain.Invoice;
import tn.esprit.skillora.payment.domain.InvoiceStatus;
import tn.esprit.skillora.payment.domain.Payment;
import tn.esprit.skillora.payment.dto.InvoiceFile;
import tn.esprit.skillora.payment.dto.InvoiceResponse;
import tn.esprit.skillora.payment.dto.PageResponse;
import tn.esprit.skillora.payment.exception.ResourceNotFoundException;
import tn.esprit.skillora.payment.repository.InvoiceRepository;
import tn.esprit.skillora.payment.security.AuthUser;
import tn.esprit.skillora.payment.security.PaymentAccessPolicy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.Year;
import java.time.ZoneOffset;

@Service
public class InvoiceService {

    private final InvoiceRepository invoices;
    private final InvoicePdfGenerator pdfGenerator;

    public InvoiceService(InvoiceRepository invoices, InvoicePdfGenerator pdfGenerator) {
        this.invoices = invoices;
        this.pdfGenerator = pdfGenerator;
    }

    /** Creates the invoice of a successful payment (same transaction as the status change). */
    @Transactional(propagation = Propagation.MANDATORY)
    public Invoice issueFor(Payment payment) {
        long sequence = invoices.nextInvoiceSequence();
        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber(String.format("INV-%d-%06d", Year.now(ZoneOffset.UTC).getValue(), sequence));
        invoice.setPayment(payment);
        invoice.setStudentId(payment.getStudentId());
        invoice.setDescription("Course: " + (payment.getCourseTitle() != null && !payment.getCourseTitle().isBlank()
                ? payment.getCourseTitle() : "#" + payment.getCourseId()));
        invoice.setAmount(payment.getAmount());
        invoice.setCurrency(payment.getCurrency());
        invoice.setStatus(InvoiceStatus.PAID);
        invoice.setIssueDate(Instant.now());
        return invoices.save(invoice);
    }

    @Transactional(readOnly = true)
    public InvoiceFile download(Long invoiceId, AuthUser requester) {
        Invoice invoice = findAndAuthorize(invoiceId, requester);
        return new InvoiceFile(invoice.getInvoiceNumber() + ".pdf", pdfGenerator.generate(invoice));
    }

    @Transactional(readOnly = true)
    public InvoiceResponse getInvoice(Long invoiceId, AuthUser requester) {
        Invoice invoice = findAndAuthorize(invoiceId, requester);
        return InvoiceResponse.of(invoice);
    }

    @Transactional(readOnly = true)
    public PageResponse<InvoiceResponse> search(String studentId, Pageable pageable) {
        Page<Invoice> invoicesPage = studentId == null || studentId.isBlank()
                ? invoices.findAll(pageable)
                : invoices.findByStudentId(studentId, pageable);
        return PageResponse.of(invoicesPage, InvoiceResponse::of);
    }

    @Transactional(readOnly = true)
    public InvoiceResponse getInvoiceByPayment(Long paymentId, AuthUser requester) {
        Invoice invoice = invoices.findByPaymentId(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Invoice for payment " + paymentId + " not found"));
        PaymentAccessPolicy.requireOwnerOrAdmin(invoice.getStudentId(), requester,
                "You can only view your own invoice");
        return InvoiceResponse.of(invoice);
    }

    private Invoice findAndAuthorize(Long invoiceId, AuthUser requester) {
        Invoice invoice = invoices.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice " + invoiceId + " not found"));
        PaymentAccessPolicy.requireOwnerOrAdmin(invoice.getStudentId(), requester,
                "You can only view your own invoice");
        return invoice;
    }
}
