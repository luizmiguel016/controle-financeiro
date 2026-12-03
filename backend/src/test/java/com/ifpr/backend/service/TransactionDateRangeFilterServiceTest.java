package com.ifpr.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ifpr.backend.dto.TransactionResponseDTO;
import com.ifpr.backend.entity.Category;
import com.ifpr.backend.entity.Transaction;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.entity.Wallet;
import com.ifpr.backend.entity.WalletMember;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.repository.CategoryRepository;
import com.ifpr.backend.repository.TransactionRepository;
import com.ifpr.backend.repository.WalletMemberRepository;

@ExtendWith(MockitoExtension.class)
class TransactionDateRangeFilterServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private WalletMemberRepository walletMemberRepository;

    private TransactionService service;
    private User requester;

    private static final LocalDate START =
            LocalDate.of(2026, 12, 1);

    private static final LocalDate END =
            LocalDate.of(2026, 12, 31);

    @BeforeEach
    void setUp() {

        service = new TransactionService(
                transactionRepository,
                categoryRepository,
                walletMemberRepository
        );

        requester = new User();
        requester.setId(3L);
    }

    @Test
    void shouldFilterTransactionsByDateRange() {

        allowAccess();

        Transaction transaction =
                createTransaction(TransactionType.EXPENSE);

        when(transactionRepository
                .findByWallet_IdAndTransactionDateBetween(
                        10L,
                        START,
                        END
                )).thenReturn(List.of(transaction));

        Optional<List<TransactionResponseDTO>> response =
                service.listByWallet(
                        10L,
                        null,
                        "2026-12-01",
                        "2026-12-31",
                        requester
                );

        assertTrue(response.isPresent());
        assertEquals(1, response.get().size());
        assertEquals(
                100L,
                response.get().get(0).id()
        );

        verify(transactionRepository)
                .findByWallet_IdAndTransactionDateBetween(
                        10L,
                        START,
                        END
                );
    }

    @Test
    void shouldCombineTypeAndDateFilters() {

        allowAccess();

        Transaction transaction =
                createTransaction(TransactionType.INCOME);

        when(transactionRepository
                .findByWallet_IdAndTypeAndTransactionDateBetween(
                        10L,
                        TransactionType.INCOME,
                        START,
                        END
                )).thenReturn(List.of(transaction));

        Optional<List<TransactionResponseDTO>> response =
                service.listByWallet(
                        10L,
                        "INCOME",
                        "2026-12-01",
                        "2026-12-31",
                        requester
                );

        assertTrue(response.isPresent());
        assertEquals(1, response.get().size());

        assertEquals(
                TransactionType.INCOME,
                response.get().get(0).type()
        );

        verify(transactionRepository)
                .findByWallet_IdAndTypeAndTransactionDateBetween(
                        10L,
                        TransactionType.INCOME,
                        START,
                        END
                );
    }

    @Test
    void shouldReturnEmptyListWhenPeriodHasNoTransactions() {

        allowAccess();

        when(transactionRepository
                .findByWallet_IdAndTransactionDateBetween(
                        10L,
                        START,
                        END
                )).thenReturn(List.of());

        Optional<List<TransactionResponseDTO>> response =
                service.listByWallet(
                        10L,
                        null,
                        "2026-12-01",
                        "2026-12-31",
                        requester
                );

        assertTrue(response.isPresent());
        assertTrue(response.get().isEmpty());
    }

    @Test
    void shouldRejectMissingEndDate() {

        allowAccess();

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> service.listByWallet(
                        10L,
                        null,
                        "2026-12-01",
                        null,
                        requester
                )
        );

        assertEquals(
                "Informe startDate e endDate juntos",
                exception.getMessage()
        );

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldRejectMissingStartDate() {

        allowAccess();

        assertThrows(
                BusinessException.class,
                () -> service.listByWallet(
                        10L,
                        null,
                        null,
                        "2026-12-31",
                        requester
                )
        );

        verifyNoInteractions(transactionRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "invalid",
            "2026-13-01",
            "2026-02-30",
            ""
    })
    void shouldRejectInvalidStartDate(String startDate) {

        allowAccess();

        assertThrows(
                BusinessException.class,
                () -> service.listByWallet(
                        10L,
                        null,
                        startDate,
                        "2026-12-31",
                        requester
                )
        );

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldRejectInvalidEndDate() {

        allowAccess();

        assertThrows(
                BusinessException.class,
                () -> service.listByWallet(
                        10L,
                        null,
                        "2026-12-01",
                        "invalid",
                        requester
                )
        );

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldRejectReversedDateRange() {

        allowAccess();

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> service.listByWallet(
                        10L,
                        null,
                        "2026-12-31",
                        "2026-12-01",
                        requester
                )
        );

        assertEquals(
                "A data inicial não pode ser posterior à data final",
                exception.getMessage()
        );

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldNotExposeTransactionsToOutsider() {

        User outsider = new User();
        outsider.setId(6L);

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L,
                6L
        )).thenReturn(Optional.empty());

        Optional<List<TransactionResponseDTO>> response =
                service.listByWallet(
                        10L,
                        "EXPENSE",
                        "2026-12-01",
                        "2026-12-31",
                        outsider
                );

        assertTrue(response.isEmpty());

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldAllowSingleDayRange() {

        allowAccess();

        LocalDate date = LocalDate.of(2026, 12, 3);

        when(transactionRepository
                .findByWallet_IdAndTransactionDateBetween(
                        10L,
                        date,
                        date
                )).thenReturn(List.of());

        Optional<List<TransactionResponseDTO>> response =
                service.listByWallet(
                        10L,
                        null,
                        "2026-12-03",
                        "2026-12-03",
                        requester
                );

        assertTrue(response.isPresent());

        verify(transactionRepository)
                .findByWallet_IdAndTransactionDateBetween(
                        10L,
                        date,
                        date
                );
    }

    private void allowAccess() {

        WalletMember membership = new WalletMember();

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L,
                3L
        )).thenReturn(Optional.of(membership));
    }

    private Transaction createTransaction(TransactionType type) {

        Wallet wallet = new Wallet();
        wallet.setId(10L);
        wallet.setOwner(requester);

        Category category = new Category();
        category.setId(20L);
        category.setUser(requester);
        category.setType(type);

        Transaction transaction = new Transaction();

        transaction.setId(100L);
        transaction.setDescription("Transação de teste");
        transaction.setAmount(new BigDecimal("150.00"));
        transaction.setType(type);
        transaction.setTransactionDate(
                LocalDate.of(2026, 12, 3)
        );
        transaction.setWallet(wallet);
        transaction.setCategory(category);
        transaction.setCreatedBy(requester);
        transaction.setCreatedAt(
                LocalDateTime.of(2026, 12, 3, 10, 0)
        );

        return transaction;
    }
}
