package com.ifpr.backend.dto;

import com.ifpr.backend.entity.WalletRole;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record WalletMemberCreationDTO(

        @NotBlank(message = "O e-mail é obrigatório")
        @Email(message = "O e-mail é inválido")
        String email,

        @NotNull(message = "O papel do membro é obrigatório")
        WalletRole role

) {
}
