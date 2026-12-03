package com.ifpr.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ifpr.backend.dto.WalletSummaryResponseDTO;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.repository.TransactionRepository;
import com.ifpr.backend.repository.WalletMemberRepository;

@ExtendWith(MockitoExtension.class)
class WalletSummaryServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private WalletMemberRepository walletMemberRepository;

    private WalletSummaryService walletSummaryService;

    @BeforeEach
    void setUp() {

        walletSummaryService = new WalletSummaryService(
                transactionRepository,
                walletMemberRepository
        );
    }

    @Test
    void shouldCalculateIncomeExpenseAndBalance() {

        User requester = createUser(3L);

        allowAccess(10L, requester);

        when(transactionRepository.sumAmountByWalletIdAndType(
                10L,
                TransactionType.INCOME
        )).thenReturn(new BigDecimal("4500.00"));

        when(transactionRepository.sumAmountByWalletIdAndType(
                10L,
                TransactionType.EXPENSE
        )).thenReturn(new BigDecimal("1250.50"));

        Optional<WalletSummaryResponseDTO> response =
                walletSummaryService.getSummary(
                        10L,
                        requester
                );

        assertTrue(response.isPresent());

        WalletSummaryResponseDTO summary = response.get();

        assertEquals(10L, summary.walletId());

        assertEquals(
                new BigDecimal("4500.00"),
                summary.totalIncome()
        );

        assertEquals(
                new BigDecimal("1250.50"),
                summary.totalExpense()
        );

        assertEquals(
                new BigDecimal("3249.50"),
                summary.balance()
        );
    }

    @Test
    void shouldReturnNegativeBalanceWhenExpensesExceedIncome() {

        User requester = createUser(3L);

        allowAccess(10L, requester);

        when(transactionRepository.sumAmountByWalletIdAndType(
                10L,
                TransactionType.INCOME
        )).thenReturn(new BigDecimal("500.00"));

        when(transactionRepository.sumAmountByWalletIdAndType(
                10L,
                TransactionType.EXPENSE
        )).thenReturn(new BigDecimal("800.00"));

        Optional<WalletSummaryResponseDTO> response =
                walletSummaryService.getSummary(
                        10L,
                        requester
                );

        assertTrue(response.isPresent());

        assertEquals(
                new BigDecimal("-300.00"),
                response.get().balance()
        );
    }

    @Test
    void shouldReturnZeroWhenWalletHasNoTransactions() {

        User requester = createUser(3L);

        allowAccess(10L, requester);

        Optional<WalletSummaryResponseDTO> response =
                walletSummaryService.getSummary(
                        10L,
                        requester
                );

        assertTrue(response.isPresent());

        WalletSummaryResponseDTO summary = response.get();

        assertEquals(
                new BigDecimal("0.00"),
                summary.totalIncome()
        );

        assertEquals(
                new BigDecimal("0.00"),
                summary.totalExpense()
        );

        assertEquals(
                new BigDecimal("0.00"),
                summary.balance()
        );

        verify(transactionRepository)
                .sumAmountByWalletIdAndType(
                        10L,
                        TransactionType.INCOME
                );

        verify(transactionRepository)
                .sumAmountByWalletIdAndType(
                        10L,
                        TransactionType.EXPENSE
                );
    }

    @Test
    void shouldHandleWalletWithOnlyIncome() {

        User requester = createUser(3L);

        allowAccess(10L, requester);

        when(transactionRepository.sumAmountByWalletIdAndType(
                10L,
                TransactionType.INCOME
        )).thenReturn(new BigDecimal("2500.00"));

        Optional<WalletSummaryResponseDTO> response =
                walletSummaryService.getSummary(
                        10L,
                        requester
                );

        assertTrue(response.isPresent());

        assertEquals(
                new BigDecimal("2500.00"),
                response.get().totalIncome()
        );

        assertEquals(
                new BigDecimal("0.00"),
                response.get().totalExpense()
        );

        assertEquals(
                new BigDecimal("2500.00"),
                response.get().balance()
        );
    }

    @Test
    void shouldHandleWalletWithOnlyExpense() {

        User requester = createUser(3L);

        allowAccess(10L, requester);

        when(transactionRepository.sumAmountByWalletIdAndType(
                10L,
                TransactionType.INCOME
        )).thenReturn(BigDecimal.ZERO);

        when(transactionRepository.sumAmountByWalletIdAndType(
                10L,
                TransactionType.EXPENSE
        )).thenReturn(new BigDecimal("120.75"));

        Optional<WalletSummaryResponseDTO> response =
                walletSummaryService.getSummary(
                        10L,
                        requester
                );

        assertTrue(response.isPresent());

        assertEquals(
                new BigDecimal("0.00"),
                response.get().totalIncome()
        );

        assertEquals(
                new BigDecimal("120.75"),
                response.get().totalExpense()
        );

        assertEquals(
                new BigDecimal("-120.75"),
                response.get().balance()
        );
    }

    @ParameterizedTest
    @ValueSource(longs = {3L, 4L, 5L})
    void shouldAllowReadAccessForEveryWalletMember(
            long userId) {

        User requester = createUser(userId);

        allowAccess(10L, requester);

        Optional<WalletSummaryResponseDTO> response =
                walletSummaryService.getSummary(
                        10L,
                        requester
                );

        assertTrue(response.isPresent());
        assertEquals(10L, response.get().walletId());

        verify(walletMemberRepository)
                .existsByWallet_IdAndUser_Id(
                        10L,
                        userId
                );
    }

    @Test
    void shouldNotExposeSummaryToUserOutsideWallet() {

        User outsider = createUser(6L);

        Optional<WalletSummaryResponseDTO> response =
                walletSummaryService.getSummary(
                        10L,
                        outsider
                );

        assertTrue(response.isEmpty());

        verify(walletMemberRepository)
                .existsByWallet_IdAndUser_Id(10L, 6L);

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldNotMixTotalsFromDifferentWallets() {

        User requester = createUser(3L);

        allowAccess(20L, requester);

        when(transactionRepository.sumAmountByWalletIdAndType(
                20L,
                TransactionType.INCOME
        )).thenReturn(new BigDecimal("100.00"));

        when(transactionRepository.sumAmountByWalletIdAndType(
                20L,
                TransactionType.EXPENSE
        )).thenReturn(new BigDecimal("30.00"));

        Optional<WalletSummaryResponseDTO> response =
                walletSummaryService.getSummary(
                        20L,
                        requester
                );

        assertTrue(response.isPresent());
        assertEquals(20L, response.get().walletId());

        assertEquals(
                new BigDecimal("70.00"),
                response.get().balance()
        );

        verify(transactionRepository)
                .sumAmountByWalletIdAndType(
                        20L,
                        TransactionType.INCOME
                );

        verify(transactionRepository)
                .sumAmountByWalletIdAndType(
                        20L,
                        TransactionType.EXPENSE
                );
    }

    private void allowAccess(
            Long walletId,
            User requester) {

        when(walletMemberRepository.existsByWallet_IdAndUser_Id(
                walletId,
                requester.getId()
        )).thenReturn(true);
    }

    private User createUser(Long id) {

        User user = new User();
        user.setId(id);

        return user;
    }
}
