package tn.esprit.classe.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ExamenPublieEvent {
    private String eventId;
    private String eventType;
    private String occurredAt;
    private String examenId;
    private String titre;
    private String courseId;
    private String teacherId;
    private String dateExamen;
    private int duree;
    private double noteTotale;
    private int nombreQuestions;
}