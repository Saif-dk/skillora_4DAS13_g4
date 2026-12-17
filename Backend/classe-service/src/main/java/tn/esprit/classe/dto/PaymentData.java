package tn.esprit.classe.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PaymentData {

    private String paymentId;
    private Long enrollmentId;
    private String studentId;
    private BigDecimal amount;
    private String currency;
}
