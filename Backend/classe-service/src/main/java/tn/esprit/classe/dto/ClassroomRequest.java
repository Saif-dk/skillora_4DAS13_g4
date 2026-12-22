package tn.esprit.classe.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ClassroomRequest {

    @NotBlank(message = "Le nom est obligatoire")
    private String name;

    private String description;

    @NotBlank(message = "L'identifiant du cours est obligatoire")
    private String courseId;

    @NotBlank(message = "L'identifiant du formateur est obligatoire")
    private String instructorId;

    @NotNull(message = "La capacitǸ est obligatoire")
    @Positive(message = "La capacitǸ doit Ǧtre positive")
    private Integer capacity;
}
