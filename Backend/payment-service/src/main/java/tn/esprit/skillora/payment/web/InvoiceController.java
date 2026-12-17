package tn.esprit.skillora.payment.web;

import tn.esprit.skillora.payment.dto.InvoiceFile;
import tn.esprit.skillora.payment.service.InvoiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/invoices")
@Tag(name = "Factures", description = "Téléchargement des factures PDF")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    /** Download an invoice as PDF (200, 404). */
    @GetMapping("/{id}/download")
    @Operation(summary = "Télécharger une facture au format PDF")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "PDF généré"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Compte désactivé"),
            @ApiResponse(responseCode = "404", description = "Facture introuvable")
    })
    public ResponseEntity<byte[]> download(@PathVariable("id") Long id) {
        InvoiceFile file = invoiceService.download(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.filename()).build().toString())
                .body(file.content());
    }
}
