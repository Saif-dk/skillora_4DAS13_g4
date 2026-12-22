package tn.esprit.classe.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class EventEnvelope {
    private String eventId;
    private String eventType;
    private Integer eventVersion;
    private String occurredAt;
    private String producer;
    private String correlationId;
    private Map<String, Object> data;
}
