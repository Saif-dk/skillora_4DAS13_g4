package com.elearning.complaint.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Contenu d'une réponse à une réclamation")
public record ReplyRequest(

        @NotBlank(message = "Le contenu ne peut pas être vide")
        @Schema(description = "Texte de la réponse", example = "Merci de me répondre rapidement.")
        String content
) {
}
