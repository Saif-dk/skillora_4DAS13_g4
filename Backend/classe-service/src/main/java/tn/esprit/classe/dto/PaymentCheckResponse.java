package tn.esprit.classe.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PaymentCheckResponse {
    private boolean exists;
    private boolean ownedByStudent;
    private String status;
    private String courseId;
    private Long classId;
    private boolean payable;
}
