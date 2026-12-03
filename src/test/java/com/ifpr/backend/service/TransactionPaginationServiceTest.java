package com.ifpr.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.ifpr.backend.dto.PagedTransactionsResponseDTO;
import com.ifpr.backend.entity.Category;
import com.ifpr.backend.entity.Transaction;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.entity.Wallet;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.repository.CategoryRepository;
import com.ifpr.backend.repository.TransactionRepository;
import com.ifpr.backend.repository.WalletMemberRepository;

@ExtendWith(MockitoExtension.class)
class TransactionPaginationServiceTest {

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
    void shouldReturnPaginatedTransactionsWithMetadata() {

        allowAccess();

        Page<Transaction> repositoryPage = new PageImpl<>(
                List.of(createTransaction()),
                PageRequest.of(0, 2),
                3
        );

        when(transactionRepository.findByWallet_Id(
                eq(10L),
                any(Pageable.class)
        )).thenReturn(repositoryPage);

        Optional<PagedTransactionsResponseDTO> response =
                service.listByWalletPage(
                        10L,
                        null,
                        null,
                        null,
                        "0",
                        "2",
                        null,
                        null,
                        requester
                );

        assertTrue(response.isPresent());

        PagedTransactionsResponseDTO result = response.get();

        assertEquals(1, result.content().size());
        assertEquals(100L, result.content().get(0).id());
        assertEquals(0, result.page());
        assertEquals(2, result.size());
        assertEquals(3L, result.totalElements());
        assertEquals(2, result.totalPages());
        assertFalse(result.last());

        ArgumentCaptor<Pageable> captor =
                ArgumentCaptor.forClass(Pageable.class);

        verify(transactionRepository).findByWallet_Id(
                eq(10L),
                captor.capture()
        );

        Pageable pageable = captor.getValue();

        assertEquals(0, pageable.getPageNumber());
        assertEquals(2, pageable.getPageSize());

        assertEquals(
                Sort.Direction.DESC,
                pageable.getSort()
                        .getOrderFor("transactionDate")
                        .getDirection()
        );
    }

    @Test
    void shouldUseDefaultPaginationValues() {

        allowAccess();

        when(transactionRepository.findByWallet_Id(
                eq(10L),
                any(Pageable.class)
        )).thenReturn(Page.empty());

        service.listByWalletPage(
                10L,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                requester
        );

        ArgumentCaptor<Pageable> captor =
                ArgumentCaptor.forClass(Pageable.class);

        verify(transactionRepository).findByWallet_Id(
                eq(10L),
                captor.capture()
        );

        assertEquals(0, captor.getValue().getPageNumber());
        assertEquals(20, captor.getValue().getPageSize());
    }

    @Test
    void shouldSortByAmountAscending() {

        allowAccess();

        when(transactionRepository.findByWallet_Id(
                eq(10L),
                any(Pageable.class)
        )).thenReturn(Page.empty());

        service.listByWalletPage(
                10L,
                null,
                null,
                null,
                "0",
                "10",
                "amount",
                "ASC",
                requester
        );

        ArgumentCaptor<Pageable> captor =
                ArgumentCaptor.forClass(Pageable.class);

        verify(transactionRepository).findByWallet_Id(
                eq(10L),
                captor.capture()
        );

        assertEquals(
                Sort.Direction.ASC,
                captor.getValue().getSort()
                        .getOrderFor("amount")
                        .getDirection()
        );

        assertEquals(
                Sort.Direction.DESC,
                captor.getValue().getSort()
                        .getOrderFor("id")
                        .getDirection()
        );
    }

    @Test
    void shouldCombinePaginationWithTransactionType() {

        allowAccess();

        when(transactionRepository.findByWallet_IdAndType(
                eq(10L),
                eq(TransactionType.EXPENSE),
                any(Pageable.class)
        )).thenReturn(Page.empty());

        Optional<PagedTransactionsResponseDTO> response =
                service.listByWalletPage(
                        10L,
                        "EXPENSE",
                        null,
                        null,
                        "0",
                        "10",
                        null,
                        null,
                        requester
                );

        assertTrue(response.isPresent());

        verify(transactionRepository).findByWallet_IdAndType(
                eq(10L),
                eq(TransactionType.EXPENSE),
                any(Pageable.class)
        );
    }

    @Test
    void shouldCombinePaginationWithDateRange() {

        allowAccess();

        when(transactionRepository
                .findByWallet_IdAndTransactionDateBetween(
                        eq(10L),
                        eq(START),
                        eq(END),
                        any(Pageable.class)
                )).thenReturn(Page.empty());

        service.listByWalletPage(
                10L,
                null,
                "2026-12-01",
                "2026-12-31",
                "0",
                "10",
                null,
                null,
                requester
        );

        verify(transactionRepository)
                .findByWallet_IdAndTransactionDateBetween(
                        eq(10L),
                        eq(START),
                        eq(END),
                        any(Pageable.class)
                );
    }

    @Test
    void shouldCombineAllFilters() {

        allowAccess();

        when(transactionRepository
                .findByWallet_IdAndTypeAndTransactionDateBetween(
                        eq(10L),
                        eq(TransactionType.INCOME),
                        eq(START),
                        eq(END),
                        any(Pageable.class)
                )).thenReturn(Page.empty());

        Optional<PagedTransactionsResponseDTO> response =
                service.listByWalletPage(
                        10L,
                        "INCOME",
                        "2026-12-01",
                        "2026-12-31",
                        "1",
                        "10",
                        "amount",
                        "ASC",
                        requester
                );

        assertTrue(response.isPresent());

        ArgumentCaptor<Pageable> captor =
                ArgumentCaptor.forClass(Pageable.class);

        verify(transactionRepository)
                .findByWallet_IdAndTypeAndTransactionDateBetween(
                        eq(10L),
                        eq(TransactionType.INCOME),
                        eq(START),
                        eq(END),
                        captor.capture()
                );

        assertEquals(1, captor.getValue().getPageNumber());
        assertEquals(10, captor.getValue().getPageSize());
    }

    @Test
    void shouldRejectUserOutsideWallet() {

        User outsider = new User();
        outsider.setId(6L);

        Optional<PagedTransactionsResponseDTO> response =
                service.listByWalletPage(
                        10L,
                        null,
                        null,
                        null,
                        "0",
                        "10",
                        null,
                        null,
                        outsider
                );

        assertTrue(response.isEmpty());

        verifyNoInteractions(transactionRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "abc"})
    void shouldRejectInvalidPage(String page) {

        allowAccess();

        assertThrows(
                BusinessException.class,
                () -> service.listByWalletPage(
                        10L, null, null, null,
                        page, "10", null, null, requester
                )
        );

        verifyNoInteractions(transactionRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "101", "abc"})
    void shouldRejectInvalidPageSize(String size) {

        allowAccess();

        assertThrows(
                BusinessException.class,
                () -> service.listByWalletPage(
                        10L, null, null, null,
                        "0", size, null, null, requester
                )
        );

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldRejectInvalidSortField() {

        allowAccess();

        assertThrows(
                BusinessException.class,
                () -> service.listByWalletPage(
                        10L, null, null, null,
                        "0", "10", "wallet.owner.id",
                        "DESC", requester
                )
        );

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldRejectInvalidDirection() {

        allowAccess();

        assertThrows(
                BusinessException.class,
                () -> service.listByWalletPage(
                        10L, null, null, null,
                        "0", "10", "amount",
                        "INVALID", requester
                )
        );

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldRejectIncompleteDateRange() {

        allowAccess();

        assertThrows(
                BusinessException.class,
                () -> service.listByWalletPage(
                        10L, null, "2026-12-01", null,
                        "0", "10", null, null, requester
                )
        );

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldRejectReversedDateRange() {

        allowAccess();

        assertThrows(
                BusinessException.class,
                () -> service.listByWalletPage(
                        10L, null,
                        "2026-12-31", "2026-12-01",
                        "0", "10", null, null, requester
                )
        );

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void shouldRejectInvalidTransactionType() {

        allowAccess();

        assertThrows(
                BusinessException.class,
                () -> service.listByWalletPage(
                        10L, "INVALID", null, null,
                        "0", "10", null, null, requester
                )
        );

        verifyNoInteractions(transactionRepository);
    }

    private void allowAccess() {

        when(walletMemberRepository.existsByWallet_IdAndUser_Id(
                10L,
                3L
        )).thenReturn(true);
    }

    private Transaction createTransaction() {

        Wallet wallet = new Wallet();
        wallet.setId(10L);
        wallet.setOwner(requester);

        Category category = new Category();
        category.setId(20L);
        category.setType(TransactionType.EXPENSE);
        category.setUser(requester);

        Transaction transaction = new Transaction();

        transaction.setId(100L);
        transaction.setDescription("Compra");
        transaction.setAmount(new BigDecimal("150.00"));
        transaction.setType(TransactionType.EXPENSE);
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
