package com.elearning.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Message de confirmation")
public class MessageResponse {

    @Schema(description = "Message informatif", example = "Mot de passe modifié avec succès")
    private String message;
}
