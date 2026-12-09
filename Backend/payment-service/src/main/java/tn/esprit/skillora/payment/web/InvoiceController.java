package tn.esprit.skillora.payment.web;

import tn.esprit.skillora.payment.dto.InvoiceFile;
import tn.esprit.skillora.payment.dto.InvoiceResponse;
import tn.esprit.skillora.payment.dto.PageResponse;
import tn.esprit.skillora.payment.security.AuthUser;
import tn.esprit.skillora.payment.service.InvoiceService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

@RestController
@RequestMapping("/api/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    /** Get invoice metadata (200, 404). */
    @GetMapping("/{id}")
    public InvoiceResponse get(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal AuthUser requester) {
        return invoiceService.getInvoice(id, requester);
    }

    /** Admin invoice search, optionally filtered to a student (200). */
    @GetMapping
    public PageResponse<InvoiceResponse> list(
            @RequestParam(name = "studentId", required = false) String studentId,
            @PageableDefault(size = 20, sort = "issueDate", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return invoiceService.search(studentId, pageable);
    }

    /** Download an invoice as PDF (200, 404). */
    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> download(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal AuthUser requester) {
        InvoiceFile file = invoiceService.download(id, requester);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.filename()).build().toString())
                .body(file.content());
    }
}
