package com.ifpr.backend.dto;

import java.math.BigDecimal;

public record WalletSummaryResponseDTO(
        Long walletId,
        BigDecimal totalIncome,
        BigDecimal totalExpense,
        BigDecimal balance
) {
}
