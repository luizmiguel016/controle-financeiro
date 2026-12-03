package com.ifpr.backend.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ifpr.backend.dto.WalletCashFlowTrendResponseDTO;
import com.ifpr.backend.dto.WalletCashFlowTrendResponseDTO.MonthlyCashFlowDTO;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.repository.TransactionRepository;
import com.ifpr.backend.repository.TransactionRepository.MonthlyAmountProjection;
import com.ifpr.backend.repository.WalletMemberRepository;

@Service
public class WalletCashFlowTrendService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final TransactionRepository transactionRepository;
    private final WalletMemberRepository walletMemberRepository;

    public WalletCashFlowTrendService(TransactionRepository transactionRepository, WalletMemberRepository walletMemberRepository) {

        this.transactionRepository = transactionRepository;
        this.walletMemberRepository = walletMemberRepository;
    }

    @Transactional(readOnly = true)
    public Optional<WalletCashFlowTrendResponseDTO> getTrend(Long walletId, String year, User requester) {

        boolean isMember =
                walletMemberRepository.existsByWallet_IdAndUser_Id(
                        walletId,
                        requester.getId()
                );

        if (!isMember) {
            return Optional.empty();
        }

        int parsedYear = parseYear(year);

        LocalDate startDate = LocalDate.of(parsedYear, 1, 1);
        LocalDate endDate = LocalDate.of(parsedYear, 12, 31);

        List<MonthlyAmountProjection> totals =
                transactionRepository.findMonthlyTotals(
                        walletId,
                        startDate,
                        endDate
                );

        BigDecimal[] incomes = new BigDecimal[13];
        BigDecimal[] expenses = new BigDecimal[13];

        Arrays.fill(incomes, ZERO);
        Arrays.fill(expenses, ZERO);

        for (MonthlyAmountProjection total : totals) {

            int month = total.getMonthNumber();

            BigDecimal amount =
                    total.getTotalAmount().setScale(2);

            if (total.getTransactionType() == TransactionType.INCOME) {
                incomes[month] = amount;
            } else {
                expenses[month] = amount;
            }
        }

        List<MonthlyCashFlowDTO> months = new ArrayList<>(12);

        for (int month = 1; month <= 12; month++) {

            BigDecimal income = incomes[month];
            BigDecimal expense = expenses[month];

            BigDecimal balance = income.subtract(expense);

            months.add(
                    new MonthlyCashFlowDTO(
                            month,
                            income,
                            expense,
                            balance
                    )
            );
        }

        WalletCashFlowTrendResponseDTO response =
                new WalletCashFlowTrendResponseDTO(
                        walletId,
                        parsedYear,
                        List.copyOf(months)
                );

        return Optional.of(response);
    }

    private int parseYear(String year) {

        int parsedYear;

        try {
            parsedYear = Integer.parseInt(year);
        } catch (NumberFormatException exception) {
            throw new BusinessException("Ano inválido para o relatório");
        }

        if (parsedYear < 1 || parsedYear > 9999) {
            throw new BusinessException("Ano inválido para o relatório");
        }

        return parsedYear;
    }
}
