package com.ifpr.backend.dto;

import java.math.BigDecimal;
import java.util.List;

public record WalletCashFlowTrendResponseDTO(
        Long walletId,
        int year,
        List<MonthlyCashFlowDTO> months
) {

    public record MonthlyCashFlowDTO(
            int month,
            BigDecimal totalIncome,
            BigDecimal totalExpense,
            BigDecimal balance
    ) {
    }
}
