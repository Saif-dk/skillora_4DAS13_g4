
package com.elearning.complaint.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.UUID;

@Schema(description = "Données de création d'une réclamation")
public record CreateComplaintRequest(

        @NotBlank(message = "Le sujet ne peut pas être vide")
        @Size(max = 150, message = "Le sujet ne doit pas dépasser 150 caractères")
        @Schema(description = "Sujet de la réclamation",
                example = "Problème avec un cours")
        String subject,

        @NotBlank(message = "La description ne peut pas être vide")
        @Schema(description = "Description détaillée du problème",
                example = "Je ne peux pas accéder au contenu.")
        String description,

        @NotNull(message = "La catégorie est obligatoire")
        @Schema(description = "UUID de la catégorie")
        UUID categoryId,

        @Positive(message = "L'identifiant du cours doit être positif")
        @Schema(
                description = "Identifiant du cours concerné (facultatif)",
                example = "12",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED
        )
        Long courseId,

        @Positive(message = "L'identifiant du paiement doit être positif")
        @Schema(
                description = "Identifiant du paiement concerné (facultatif)",
                example = "25",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED
        )
        Long paymentId

) {
    @AssertTrue(message = "Une réclamation ne peut concerner qu'un cours ou un paiement, pas les deux.")
    @JsonIgnore
    @Schema(hidden = true)
    public boolean isCourseAndPaymentExclusive() {
        return courseId == null || paymentId == null;
    }
}
