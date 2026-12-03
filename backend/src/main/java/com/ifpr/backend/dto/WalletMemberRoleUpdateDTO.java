package com.ifpr.backend.dto;

import com.ifpr.backend.entity.WalletRole;

import jakarta.validation.constraints.NotNull;

public record WalletMemberRoleUpdateDTO(

        @NotNull(message = "O papel do membro é obrigatório")
        WalletRole role

) {
}
