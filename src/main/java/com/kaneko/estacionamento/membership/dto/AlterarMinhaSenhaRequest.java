package com.kaneko.estacionamento.membership.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Payload para troca da propria senha pelo usuario autenticado ({@code POST /api/v1/me/password}). */
@JsonIgnoreProperties(ignoreUnknown = false)
public record AlterarMinhaSenhaRequest(
        @NotBlank(message = "A senha atual é obrigatória.")
        String currentPassword,

        @NotBlank(message = "A nova senha é obrigatória.")
        @Size(min = 6, max = 72, message = "A nova senha deve ter entre 6 e 72 caracteres.")
        String newPassword
) {
}
