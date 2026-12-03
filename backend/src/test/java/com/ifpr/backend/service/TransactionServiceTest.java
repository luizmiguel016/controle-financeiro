package com.ifpr.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.ifpr.backend.dto.TransactionCreationDTO;
import com.ifpr.backend.dto.TransactionResponseDTO;
import com.ifpr.backend.dto.TransactionUpdateDTO;
import com.ifpr.backend.entity.Category;
import com.ifpr.backend.entity.Transaction;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.entity.Wallet;
import com.ifpr.backend.entity.WalletMember;
import com.ifpr.backend.entity.WalletRole;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.repository.CategoryRepository;
import com.ifpr.backend.repository.TransactionRepository;
import com.ifpr.backend.repository.WalletMemberRepository;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private WalletMemberRepository walletMemberRepository;

    private TransactionService transactionService;

    private User owner;
    private User editor;
    private User viewer;
    private User outsider;

    private Wallet wallet;
    private Category ownerCategory;
    private Category editorCategory;

    private static final LocalDate TRANSACTION_DATE =
            LocalDate.of(2026, 12, 2);

    private static final LocalDateTime CREATED_AT =
            LocalDateTime.of(2026, 12, 1, 10, 0);

    @BeforeEach
    void setUp() {

        transactionService = new TransactionService(
                transactionRepository,
                categoryRepository,
                walletMemberRepository
        );

        owner = createUser(3L);
        editor = createUser(4L);
        viewer = createUser(5L);
        outsider = createUser(6L);

        wallet = createWallet(10L, owner);

        ownerCategory = createCategory(
                20L,
                owner,
                TransactionType.EXPENSE
        );

        editorCategory = createCategory(
                30L,
                editor,
                TransactionType.EXPENSE
        );
    }

    @Test
    void shouldCreateTransactionAsOwner() {

        grantAccess(wallet, owner, WalletRole.OWNER);

        when(categoryRepository.findByIdAndUser_Id(20L, 3L))
                .thenReturn(Optional.of(ownerCategory));

        when(transactionRepository.save(any(Transaction.class)))
                .thenAnswer(invocation -> {
                    Transaction saved = invocation.getArgument(0);
                    saved.setId(100L);
                    return saved;
                });

        Optional<TransactionResponseDTO> response =
                transactionService.create(
                        creationRequest(20L),
                        owner
                );

        assertTrue(response.isPresent());
        assertEquals(100L, response.get().id());
        assertEquals("Supermercado", response.get().description());
        assertEquals(new BigDecimal("189.90"), response.get().amount());
        assertEquals(3L, response.get().createdById());
        assertNotNull(response.get().createdAt());

        ArgumentCaptor<Transaction> captor =
                ArgumentCaptor.forClass(Transaction.class);

        verify(transactionRepository).save(captor.capture());

        Transaction savedTransaction = captor.getValue();

        assertSame(wallet, savedTransaction.getWallet());
        assertSame(ownerCategory, savedTransaction.getCategory());
        assertSame(owner, savedTransaction.getCreatedBy());
    }

    @Test
    void shouldCreateTransactionAsEditorUsingOwnCategory() {

        grantAccess(wallet, editor, WalletRole.EDITOR);

        when(categoryRepository.findByIdAndUser_Id(30L, 4L))
                .thenReturn(Optional.of(editorCategory));

        when(transactionRepository.save(any(Transaction.class)))
                .thenAnswer(invocation -> {
                    Transaction saved = invocation.getArgument(0);
                    saved.setId(101L);
                    return saved;
                });

        Optional<TransactionResponseDTO> response =
                transactionService.create(
                        creationRequest(30L),
                        editor
                );

        assertTrue(response.isPresent());
        assertEquals(101L, response.get().id());
        assertEquals(10L, response.get().walletId());
        assertEquals(30L, response.get().categoryId());
        assertEquals(4L, response.get().createdById());

        verify(categoryRepository)
                .findByIdAndUser_Id(30L, 4L);
    }

    @Test
    void shouldRejectCreationByViewer() {

        grantAccess(wallet, viewer, WalletRole.VIEWER);

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> transactionService.create(
                        creationRequest(20L),
                        viewer
                )
        );

        assertEquals(
                "Somente proprietário ou editor podem modificar transações",
                exception.getMessage()
        );

        verifyNoInteractions(
                categoryRepository,
                transactionRepository
        );
    }

    @Test
    void shouldNotCreateTransactionForOutsider() {

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, 6L
        )).thenReturn(Optional.empty());

        Optional<TransactionResponseDTO> response =
                transactionService.create(
                        creationRequest(20L),
                        outsider
                );

        assertTrue(response.isEmpty());

        verifyNoInteractions(
                categoryRepository,
                transactionRepository
        );
    }

    @Test
    void shouldNotCreateUsingAnotherUsersCategory() {

        grantAccess(wallet, editor, WalletRole.EDITOR);

        when(categoryRepository.findByIdAndUser_Id(20L, 4L))
                .thenReturn(Optional.empty());

        Optional<TransactionResponseDTO> response =
                transactionService.create(
                        creationRequest(20L),
                        editor
                );

        assertTrue(response.isEmpty());

        verify(transactionRepository, never())
                .save(any(Transaction.class));
    }

    @Test
    void shouldRejectIncompatibleCategoryOnCreation() {

        grantAccess(wallet, owner, WalletRole.OWNER);

        Category incomeCategory = createCategory(
                21L,
                owner,
                TransactionType.INCOME
        );

        when(categoryRepository.findByIdAndUser_Id(21L, 3L))
                .thenReturn(Optional.of(incomeCategory));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> transactionService.create(
                        creationRequest(21L),
                        owner
                )
        );

        assertEquals(
                "O tipo da transação deve corresponder ao tipo da categoria",
                exception.getMessage()
        );

        verifyNoInteractions(transactionRepository);
    }

    @ParameterizedTest
    @EnumSource(WalletRole.class)
    void shouldListTransactionsForAllMemberRoles(WalletRole role) {

        User requester = userForRole(role);

        grantAccess(wallet, requester, role);

        Transaction transaction = existingTransaction();

        when(transactionRepository.findByWallet_Id(10L))
                .thenReturn(List.of(transaction));

        Optional<List<TransactionResponseDTO>> response =
                transactionService.listByWallet(
                        10L,
                        requester
                );

        assertTrue(response.isPresent());
        assertEquals(1, response.get().size());

        TransactionResponseDTO result = response.get().get(0);

        assertEquals(100L, result.id());
        assertEquals(10L, result.walletId());
        assertEquals(3L, result.createdById());
    }

    @Test
    void shouldReturnEmptyListForWalletWithoutTransactions() {

        grantAccess(wallet, viewer, WalletRole.VIEWER);

        when(transactionRepository.findByWallet_Id(10L))
                .thenReturn(List.of());

        Optional<List<TransactionResponseDTO>> response =
                transactionService.listByWallet(
                        10L,
                        viewer
                );

        assertTrue(response.isPresent());
        assertTrue(response.get().isEmpty());
    }

    @Test
    void shouldNotListTransactionsForOutsider() {

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, 6L
        )).thenReturn(Optional.empty());

        Optional<List<TransactionResponseDTO>> response =
                transactionService.listByWallet(
                        10L,
                        outsider
                );

        assertTrue(response.isEmpty());

        verifyNoInteractions(transactionRepository);
    }

    @ParameterizedTest
    @EnumSource(WalletRole.class)
    void shouldFindTransactionForAllMemberRoles(WalletRole role) {

        User requester = userForRole(role);

        when(transactionRepository.findById(100L))
                .thenReturn(Optional.of(existingTransaction()));

        when(walletMemberRepository.existsByWallet_IdAndUser_Id(
                10L,
                requester.getId()
        )).thenReturn(true);

        Optional<TransactionResponseDTO> response =
                transactionService.findById(
                        100L,
                        requester
                );

        assertTrue(response.isPresent());
        assertEquals(100L, response.get().id());
        assertEquals(10L, response.get().walletId());
        assertEquals(20L, response.get().categoryId());
    }

    @Test
    void shouldNotExposeTransactionToOutsider() {

        when(transactionRepository.findById(100L))
                .thenReturn(Optional.of(existingTransaction()));

        when(walletMemberRepository.existsByWallet_IdAndUser_Id(
                10L, 6L
        )).thenReturn(false);

        Optional<TransactionResponseDTO> response =
                transactionService.findById(
                        100L,
                        outsider
                );

        assertTrue(response.isEmpty());
    }

    @Test
    void shouldReturnEmptyForUnknownTransaction() {

        when(transactionRepository.findById(999L))
                .thenReturn(Optional.empty());

        Optional<TransactionResponseDTO> response =
                transactionService.findById(
                        999L,
                        owner
                );

        assertTrue(response.isEmpty());

        verifyNoInteractions(walletMemberRepository);
    }

    @ParameterizedTest
    @EnumSource(
            value = WalletRole.class,
            names = {"OWNER", "EDITOR"}
    )
    void shouldUpdateAsOwnerOrEditorPreservingAuditFields(
            WalletRole role) {

        User requester = userForRole(role);

        Category category =
                role == WalletRole.OWNER
                        ? ownerCategory
                        : editorCategory;

        Transaction transaction = existingTransaction();

        when(transactionRepository.findById(100L))
                .thenReturn(Optional.of(transaction));

        grantAccess(wallet, requester, role);

        when(categoryRepository.findByIdAndUser_Id(
                category.getId(),
                requester.getId()
        )).thenReturn(Optional.of(category));

        when(transactionRepository.save(transaction))
                .thenReturn(transaction);

        Optional<TransactionResponseDTO> response =
                transactionService.update(
                        100L,
                        updateRequest(
                                10L,
                                category.getId()
                        ),
                        requester
                );

        assertTrue(response.isPresent());
        assertEquals("Compra atualizada", response.get().description());
        assertEquals(new BigDecimal("120.00"), response.get().amount());
        assertEquals(3L, response.get().createdById());
        assertEquals(CREATED_AT, response.get().createdAt());
        assertEquals(category.getId(), response.get().categoryId());

        assertSame(owner, transaction.getCreatedBy());
        assertEquals(CREATED_AT, transaction.getCreatedAt());

        verify(transactionRepository).save(transaction);
    }

    @Test
    void shouldMoveTransactionBetweenEditableWallets() {

        Wallet destinationWallet = createWallet(11L, outsider);
        Transaction transaction = existingTransaction();

        when(transactionRepository.findById(100L))
                .thenReturn(Optional.of(transaction));

        grantAccess(wallet, editor, WalletRole.EDITOR);

        grantAccess(
                destinationWallet,
                editor,
                WalletRole.EDITOR
        );

        when(categoryRepository.findByIdAndUser_Id(30L, 4L))
                .thenReturn(Optional.of(editorCategory));

        when(transactionRepository.save(transaction))
                .thenReturn(transaction);

        Optional<TransactionResponseDTO> response =
                transactionService.update(
                        100L,
                        updateRequest(11L, 30L),
                        editor
                );

        assertTrue(response.isPresent());
        assertEquals(11L, response.get().walletId());
        assertEquals(3L, response.get().createdById());
        assertEquals(CREATED_AT, response.get().createdAt());

        assertSame(destinationWallet, transaction.getWallet());
    }

    @Test
    void shouldRejectMovingToWalletWithoutMembership() {

        Transaction transaction = existingTransaction();

        when(transactionRepository.findById(100L))
                .thenReturn(Optional.of(transaction));

        grantAccess(wallet, editor, WalletRole.EDITOR);

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                11L, 4L
        )).thenReturn(Optional.empty());

        Optional<TransactionResponseDTO> response =
                transactionService.update(
                        100L,
                        updateRequest(11L, 30L),
                        editor
                );

        assertTrue(response.isEmpty());
        assertSame(wallet, transaction.getWallet());

        verify(transactionRepository, never())
                .save(any(Transaction.class));

        verifyNoInteractions(categoryRepository);
    }

    @Test
    void shouldRejectMovingToViewerOnlyWallet() {

        Wallet destinationWallet = createWallet(11L, outsider);
        Transaction transaction = existingTransaction();

        when(transactionRepository.findById(100L))
                .thenReturn(Optional.of(transaction));

        grantAccess(wallet, editor, WalletRole.EDITOR);

        grantAccess(
                destinationWallet,
                editor,
                WalletRole.VIEWER
        );

        assertThrows(
                AccessDeniedException.class,
                () -> transactionService.update(
                        100L,
                        updateRequest(11L, 30L),
                        editor
                )
        );

        assertSame(wallet, transaction.getWallet());

        verify(transactionRepository, never())
                .save(any(Transaction.class));

        verifyNoInteractions(categoryRepository);
    }

    @Test
    void shouldNotUpdateTransactionFromInaccessibleWallet() {

        Transaction transaction = existingTransaction();

        when(transactionRepository.findById(100L))
                .thenReturn(Optional.of(transaction));

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, 6L
        )).thenReturn(Optional.empty());

        Optional<TransactionResponseDTO> response =
                transactionService.update(
                        100L,
                        updateRequest(10L, 20L),
                        outsider
                );

        assertTrue(response.isEmpty());
        assertEquals("Compra original", transaction.getDescription());

        verify(transactionRepository, never())
                .save(any(Transaction.class));

        verifyNoInteractions(categoryRepository);
    }

    @Test
    void shouldRejectUpdateByViewer() {

        when(transactionRepository.findById(100L))
                .thenReturn(Optional.of(existingTransaction()));

        grantAccess(wallet, viewer, WalletRole.VIEWER);

        assertThrows(
                AccessDeniedException.class,
                () -> transactionService.update(
                        100L,
                        updateRequest(10L, 20L),
                        viewer
                )
        );

        verify(transactionRepository, never())
                .save(any(Transaction.class));

        verifyNoInteractions(categoryRepository);
    }

    @Test
    void shouldRejectCategoryBelongingToAnotherUserOnUpdate() {

        Transaction transaction = existingTransaction();

        when(transactionRepository.findById(100L))
                .thenReturn(Optional.of(transaction));

        grantAccess(wallet, editor, WalletRole.EDITOR);

        when(categoryRepository.findByIdAndUser_Id(20L, 4L))
                .thenReturn(Optional.empty());

        Optional<TransactionResponseDTO> response =
                transactionService.update(
                        100L,
                        updateRequest(10L, 20L),
                        editor
                );

        assertTrue(response.isEmpty());
        assertEquals("Compra original", transaction.getDescription());

        verify(transactionRepository, never())
                .save(any(Transaction.class));
    }

    @Test
    void shouldRejectIncompatibleCategoryTypeOnUpdate() {

        Transaction transaction = existingTransaction();

        Category incomeCategory = createCategory(
                31L,
                editor,
                TransactionType.INCOME
        );

        when(transactionRepository.findById(100L))
                .thenReturn(Optional.of(transaction));

        grantAccess(wallet, editor, WalletRole.EDITOR);

        when(categoryRepository.findByIdAndUser_Id(31L, 4L))
                .thenReturn(Optional.of(incomeCategory));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> transactionService.update(
                        100L,
                        updateRequest(10L, 31L),
                        editor
                )
        );

        assertEquals(
                "O tipo da transação deve corresponder ao tipo da categoria",
                exception.getMessage()
        );

        assertEquals("Compra original", transaction.getDescription());

        verify(transactionRepository, never())
                .save(any(Transaction.class));
    }

    @ParameterizedTest
    @EnumSource(
            value = WalletRole.class,
            names = {"OWNER", "EDITOR"}
    )
    void shouldDeleteTransactionAsOwnerOrEditor(WalletRole role) {

        User requester = userForRole(role);
        Transaction transaction = existingTransaction();

        when(transactionRepository.findById(100L))
                .thenReturn(Optional.of(transaction));

        grantAccess(wallet, requester, role);

        boolean deleted =
                transactionService.delete(
                        100L,
                        requester
                );

        assertTrue(deleted);

        verify(transactionRepository).delete(transaction);
    }

    @Test
    void shouldRejectDeletionByViewer() {

        when(transactionRepository.findById(100L))
                .thenReturn(Optional.of(existingTransaction()));

        grantAccess(wallet, viewer, WalletRole.VIEWER);

        assertThrows(
                AccessDeniedException.class,
                () -> transactionService.delete(
                        100L,
                        viewer
                )
        );

        verify(transactionRepository, never())
                .delete(any(Transaction.class));
    }

    @Test
    void shouldNotDeleteTransactionForOutsider() {

        when(transactionRepository.findById(100L))
                .thenReturn(Optional.of(existingTransaction()));

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, 6L
        )).thenReturn(Optional.empty());

        boolean deleted =
                transactionService.delete(
                        100L,
                        outsider
                );

        assertFalse(deleted);

        verify(transactionRepository, never())
                .delete(any(Transaction.class));
    }

    @Test
    void shouldNotDeleteUnknownTransaction() {

        when(transactionRepository.findById(999L))
                .thenReturn(Optional.empty());

        boolean deleted =
                transactionService.delete(
                        999L,
                        owner
                );

        assertFalse(deleted);

        verifyNoInteractions(walletMemberRepository);
    }

    @Test
    void shouldRejectInvalidOwnerMembership() {

        grantAccess(wallet, editor, WalletRole.OWNER);

        assertThrows(
                AccessDeniedException.class,
                () -> transactionService.create(
                        creationRequest(30L),
                        editor
                )
        );

        verifyNoInteractions(
                categoryRepository,
                transactionRepository
        );
    }

    private void grantAccess(
            Wallet targetWallet,
            User requester,
            WalletRole role) {

        WalletMember membership = new WalletMember();

        membership.setWallet(targetWallet);
        membership.setUser(requester);
        membership.setRole(role);

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                targetWallet.getId(),
                requester.getId()
        )).thenReturn(Optional.of(membership));
    }

    private User userForRole(WalletRole role) {

        return switch (role) {
            case OWNER -> owner;
            case EDITOR -> editor;
            case VIEWER -> viewer;
        };
    }

    private User createUser(Long id) {

        User user = new User();
        user.setId(id);

        return user;
    }

    private Wallet createWallet(
            Long id,
            User walletOwner) {

        Wallet createdWallet = new Wallet();

        createdWallet.setId(id);
        createdWallet.setOwner(walletOwner);
        createdWallet.setName("Carteira compartilhada");

        return createdWallet;
    }

    private Category createCategory(
            Long id,
            User categoryOwner,
            TransactionType type) {

        Category category = new Category();

        category.setId(id);
        category.setUser(categoryOwner);
        category.setType(type);

        return category;
    }

    private Transaction existingTransaction() {

        Transaction transaction = new Transaction();

        transaction.setId(100L);
        transaction.setDescription("Compra original");
        transaction.setAmount(new BigDecimal("100.00"));
        transaction.setType(TransactionType.EXPENSE);
        transaction.setTransactionDate(TRANSACTION_DATE);
        transaction.setWallet(wallet);
        transaction.setCategory(ownerCategory);
        transaction.setCreatedBy(owner);
        transaction.setCreatedAt(CREATED_AT);

        return transaction;
    }

    private TransactionCreationDTO creationRequest(Long categoryId) {

        return new TransactionCreationDTO(
                "  Supermercado  ",
                new BigDecimal("189.90"),
                TransactionType.EXPENSE,
                TRANSACTION_DATE,
                10L,
                categoryId
        );
    }

    private TransactionUpdateDTO updateRequest(
            Long destinationWalletId,
            Long categoryId) {

        return new TransactionUpdateDTO(
                "  Compra atualizada  ",
                new BigDecimal("120.00"),
                TransactionType.EXPENSE,
                TRANSACTION_DATE,
                destinationWalletId,
                categoryId
        );
    }
}
