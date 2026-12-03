package com.ifpr.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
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
class TransactionTypeFilterServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private WalletMemberRepository walletMemberRepository;

    private TransactionService service;

    private User requester;

    @BeforeEach
    void setUp() {

        service = new TransactionService(
                transactionRepository,
                categoryRepository,
                walletMemberRepository
        );

        requester = createUser(3L);
    }

    @Test
    void shouldReturnOnlyIncomeTransactions() {

        allowAccess();

        when(transactionRepository.findByWallet_IdAndType(
                10L,
                TransactionType.INCOME
        )).thenReturn(
                List.of(createTransaction(TransactionType.INCOME))
        );

        Optional<List<TransactionResponseDTO>> result =
                service.listByWallet(
                        10L,
                        "INCOME",
                        requester
                );

        assertTrue(result.isPresent());
        assertEquals(1, result.get().size());
        assertEquals(
                TransactionType.INCOME,
                result.get().get(0).type()
        );

        verify(transactionRepository).findByWallet_IdAndType(
                10L,
                TransactionType.INCOME
        );

        verify(transactionRepository, never())
                .findByWallet_Id(10L);
    }

    @Test
    void shouldReturnEmptyListWhenNoExpenseExists() {

        allowAccess();

        when(transactionRepository.findByWallet_IdAndType(
                10L,
                TransactionType.EXPENSE
        )).thenReturn(List.of());

        Optional<List<TransactionResponseDTO>> result =
                service.listByWallet(
                        10L,
                        "EXPENSE",
                        requester
                );

        assertTrue(result.isPresent());
        assertTrue(result.get().isEmpty());

        verify(transactionRepository).findByWallet_IdAndType(
                10L,
                TransactionType.EXPENSE
        );
    }

    @Test
    void shouldPreserveUnfilteredListing() {

        allowAccess();

        when(transactionRepository.findByWallet_Id(10L))
                .thenReturn(List.of());

        Optional<List<TransactionResponseDTO>> result =
                service.listByWallet(
                        10L,
                        requester
                );

        assertTrue(result.isPresent());
        assertTrue(result.get().isEmpty());

        verify(transactionRepository).findByWallet_Id(10L);
    }

    @Test
    void shouldRejectOutsiderBeforeQueryingTransactions() {

        User outsider = createUser(6L);

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L,
                6L
        )).thenReturn(Optional.empty());

        Optional<List<TransactionResponseDTO>> result =
                service.listByWallet(
                        10L,
                        "INCOME",
                        outsider
                );

        assertTrue(result.isEmpty());

        verifyNoInteractions(transactionRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"OTHER", "", "income"})
    void shouldRejectInvalidTransactionType(String type) {

        allowAccess();

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> service.listByWallet(
                        10L,
                        type,
                        requester
                )
        );

        assertEquals(
                "Tipo de transação inválido: utilize INCOME ou EXPENSE",
                exception.getMessage()
        );

        verifyNoInteractions(transactionRepository);
    }

    private void allowAccess() {

        WalletMember membership = new WalletMember();

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L,
                requester.getId()
        )).thenReturn(Optional.of(membership));
    }

    private User createUser(Long id) {

        User user = new User();
        user.setId(id);

        return user;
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
        transaction.setTransactionDate(LocalDate.of(2026, 12, 3));
        transaction.setWallet(wallet);
        transaction.setCategory(category);
        transaction.setCreatedBy(requester);
        transaction.setCreatedAt(
                LocalDateTime.of(2026, 12, 3, 10, 0)
        );

        return transaction;
    }
}
