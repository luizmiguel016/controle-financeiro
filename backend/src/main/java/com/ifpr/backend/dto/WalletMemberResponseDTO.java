package com.ifpr.backend.dto;

import java.time.LocalDateTime;

import com.ifpr.backend.entity.WalletRole;

public record WalletMemberResponseDTO(
        Long id,
        Long walletId,
        Long userId,
        String userName,
        String userEmail,
        WalletRole role,
        LocalDateTime joinedAt
) {
}
