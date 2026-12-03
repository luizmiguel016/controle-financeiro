package com.ifpr.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ifpr.backend.dto.WalletCashFlowTrendResponseDTO;
import com.ifpr.backend.dto.WalletCashFlowTrendResponseDTO.MonthlyCashFlowDTO;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.repository.TransactionRepository;
import com.ifpr.backend.repository.TransactionRepository.MonthlyAmountProjection;
import com.ifpr.backend.repository.WalletMemberRepository;

@ExtendWith(MockitoExtension.class)
class WalletCashFlowTrendServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private WalletMemberRepository walletMemberRepository;

    private WalletCashFlowTrendService service;

    private static final LocalDate START =
            LocalDate.of(2026, 1, 1);

    private static final LocalDate END =
            LocalDate.of(2026, 12, 31);

    @BeforeEach
    void setUp() {

        service = new WalletCashFlowTrendService(
                transactionRepository,
                walletMemberRepository
        );
    }

    @Test
    void shouldAggregateMonthsAndFillMissingMonths() {

        User requester = createUser(3L);

        allowAccess(10L, requester);

        when(transactionRepository.findMonthlyTotals(
                10L, START, END
        )).thenReturn(List.of(
                projection(1, TransactionType.INCOME, "1000.00"),
                projection(1, TransactionType.EXPENSE, "150.50"),
                projection(3, TransactionType.EXPENSE, "200.00")
        ));

        Optional<WalletCashFlowTrendResponseDTO> result =
                service.getTrend(10L, "2026", requester);

        assertTrue(result.isPresent());

        WalletCashFlowTrendResponseDTO response = result.get();

        assertEquals(10L, response.walletId());
        assertEquals(2026, response.year());
        assertEquals(12, response.months().size());

        MonthlyCashFlowDTO january = response.months().get(0);

        assertEquals(1, january.month());
        assertEquals(new BigDecimal("1000.00"), january.totalIncome());
        assertEquals(new BigDecimal("150.50"), january.totalExpense());
        assertEquals(new BigDecimal("849.50"), january.balance());

        MonthlyCashFlowDTO february = response.months().get(1);

        assertEquals(2, february.month());
        assertEquals(new BigDecimal("0.00"), february.totalIncome());
        assertEquals(new BigDecimal("0.00"), february.totalExpense());
        assertEquals(new BigDecimal("0.00"), february.balance());

        MonthlyCashFlowDTO march = response.months().get(2);

        assertEquals(3, march.month());
        assertEquals(new BigDecimal("-200.00"), march.balance());

        MonthlyCashFlowDTO december = response.months().get(11);

        assertEquals(12, december.month());
        assertEquals(new BigDecimal("0.00"), december.balance());

        verify(transactionRepository)
                .findMonthlyTotals(10L, START, END);
    }

    @Test
    void shouldReturnTwelveZeroMonthsWithoutTransactions() {

        User requester = createUser(3L);

        allowAccess(10L, requester);

        Optional<WalletCashFlowTrendResponseDTO> result =
                service.getTrend(10L, "2026", requester);

        assertTrue(result.isPresent());
        assertEquals(12, result.get().months().size());

        for (int month = 1; month <= 12; month++) {

            MonthlyCashFlowDTO item =
                    result.get().months().get(month - 1);

            assertEquals(month, item.month());
            assertEquals(new BigDecimal("0.00"), item.totalIncome());
            assertEquals(new BigDecimal("0.00"), item.totalExpense());
            assertEquals(new BigDecimal("0.00"), item.balance());
        }
    }

    @Test
    void shouldCalculateNegativeMonthlyBalance() {

        User requester = createUser(3L);

        allowAccess(10L, requester);

        when(transactionRepository.findMonthlyTotals(
                10L, START, END
        )).thenReturn(List.of(
                projection(12, TransactionType.EXPENSE, "900.00")
        ));

        Optional<WalletCashFlowTrendResponseDTO> result =
                service.getTrend(10L, "2026", requester);

        assertTrue(result.isPresent());

        MonthlyCashFlowDTO december =
                result.get().months().get(11);

        assertEquals(new BigDecimal("0.00"), december.totalIncome());
        assertEquals(new BigDecimal("900.00"), december.totalExpense());
        assertEquals(new BigDecimal("-900.00"), december.balance());
    }

    @ParameterizedTest
    @ValueSource(longs = {3L, 4L, 5L})
    void shouldAllowWalletMembers(long userId) {

        User requester = createUser(userId);

        allowAccess(10L, requester);

        Optional<WalletCashFlowTrendResponseDTO> result =
                service.getTrend(10L, "2026", requester);

        assertTrue(result.isPresent());

        assertEquals(12, result.get().months().size());

        verify(walletMemberRepository)
                .existsByWallet_IdAndUser_Id(
                        10L,
                        userId
                );
    }

    @Test
    void shouldNotExposeTrendToOutsider() {

        User outsider = createUser(6L);

        Optional<WalletCashFlowTrendResponseDTO> result =
                service.getTrend(10L, "2026", outsider);

        assertTrue(result.isEmpty());

        verify(walletMemberRepository)
                .existsByWallet_IdAndUser_Id(10L, 6L);

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldUseCorrectYearBoundaries() {

        User requester = createUser(3L);

        allowAccess(10L, requester);

        Optional<WalletCashFlowTrendResponseDTO> result =
                service.getTrend(10L, "2028", requester);

        assertTrue(result.isPresent());
        assertEquals(2028, result.get().year());

        verify(transactionRepository).findMonthlyTotals(
                10L,
                LocalDate.of(2028, 1, 1),
                LocalDate.of(2028, 12, 31)
        );
    }

    @Test
    void shouldKeepWalletTotalsIsolated() {

        User requester = createUser(3L);

        allowAccess(20L, requester);

        when(transactionRepository.findMonthlyTotals(
                20L, START, END
        )).thenReturn(List.of(
                projection(6, TransactionType.INCOME, "500.00")
        ));

        Optional<WalletCashFlowTrendResponseDTO> result =
                service.getTrend(20L, "2026", requester);

        assertTrue(result.isPresent());
        assertEquals(20L, result.get().walletId());

        assertEquals(
                new BigDecimal("500.00"),
                result.get().months().get(5).balance()
        );

        verify(transactionRepository)
                .findMonthlyTotals(20L, START, END);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "10000", "abc", ""})
    void shouldRejectInvalidYear(String year) {

        User requester = createUser(3L);

        allowAccess(10L, requester);

        assertThrows(
                BusinessException.class,
                () -> service.getTrend(
                        10L,
                        year,
                        requester
                )
        );

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldRejectMissingYear() {

        User requester = createUser(3L);

        allowAccess(10L, requester);

        assertThrows(
                BusinessException.class,
                () -> service.getTrend(
                        10L,
                        null,
                        requester
                )
        );

        verifyNoInteractions(transactionRepository);
    }

    private User createUser(Long id) {

        User user = new User();
        user.setId(id);

        return user;
    }

    private void allowAccess(Long walletId, User requester) {

        when(walletMemberRepository.existsByWallet_IdAndUser_Id(
                walletId,
                requester.getId()
        )).thenReturn(true);
    }

    
    private MonthlyAmountProjection projection(int month, TransactionType type, String amount) {

    return new MonthlyAmountProjection() {

        @Override
        public Integer getMonthNumber() {
            return month;
        }

        @Override
        public TransactionType getTransactionType() {
            return type;
        }

        @Override
        public BigDecimal getTotalAmount() {
            return new BigDecimal(amount);
        }
    };
}

}
