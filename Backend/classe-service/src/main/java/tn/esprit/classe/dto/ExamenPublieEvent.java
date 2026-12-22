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
    private Integer eventVersion;
    private String occurredAt;
    private String producer;
    private String correlationId;
    private ExamData data;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ExamData {
        private String examId;
        private String courseId;
        private String classId;
        private String title;
        private String startsAt;
        private String publishedAt;
    }
}