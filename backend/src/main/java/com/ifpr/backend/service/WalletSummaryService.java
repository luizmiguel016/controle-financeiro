package com.ifpr.backend.service;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ifpr.backend.dto.WalletSummaryResponseDTO;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.repository.TransactionRepository;
import com.ifpr.backend.repository.WalletMemberRepository;

@Service
public class WalletSummaryService {

    private final TransactionRepository transactionRepository;
    private final WalletMemberRepository walletMemberRepository;

    public WalletSummaryService(TransactionRepository transactionRepository, WalletMemberRepository walletMemberRepository) {

        this.transactionRepository = transactionRepository;
        this.walletMemberRepository = walletMemberRepository;
    }

    @Transactional(readOnly = true)
    public Optional<WalletSummaryResponseDTO> getSummary(Long walletId, User requester) {

        boolean isMember =
                walletMemberRepository.existsByWallet_IdAndUser_Id(
                        walletId,
                        requester.getId()
                );

        if (!isMember) {
            return Optional.empty();
        }

        BigDecimal totalIncome = getTotal(walletId, TransactionType.INCOME);

        BigDecimal totalExpense = getTotal(walletId, TransactionType.EXPENSE);

        BigDecimal balance = totalIncome.subtract(totalExpense);

        WalletSummaryResponseDTO response =
                new WalletSummaryResponseDTO(
                        walletId,
                        totalIncome,
                        totalExpense,
                        balance
                );

        return Optional.of(response);
    }

    private BigDecimal getTotal(Long walletId, TransactionType type) {

        BigDecimal total =
                transactionRepository.sumAmountByWalletIdAndType(
                        walletId,
                        type
                );

        if (total == null) {
            return BigDecimal.ZERO.setScale(2);
        }

        return total.setScale(2);
    }
}
