package com.ifpr.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
class WalletTransactionServiceTest {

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

        wallet = new Wallet();
        wallet.setId(10L);
        wallet.setName("Carteira Compartilhada");
        wallet.setOwner(owner);

        ownerCategory = createCategory(20L, owner);
        editorCategory = createCategory(30L, editor);
    }

    @ParameterizedTest
    @EnumSource(
            value = WalletRole.class,
            names = {"OWNER", "EDITOR"}
    )
    void shouldCreateInWalletAsOwnerOrEditor(WalletRole role) {

        User requester =
                role == WalletRole.OWNER ? owner : editor;

        Category category =
                role == WalletRole.OWNER
                        ? ownerCategory
                        : editorCategory;

        WalletMember membership =
                createMembership(requester, role);

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L,
                requester.getId()
        )).thenReturn(Optional.of(membership));

        when(categoryRepository.findByIdAndUser_Id(
                category.getId(),
                requester.getId()
        )).thenReturn(Optional.of(category));

        when(transactionRepository.save(any(Transaction.class)))
                .thenAnswer(invocation -> {
                    Transaction transaction = invocation.getArgument(0);
                    transaction.setId(100L);
                    return transaction;
                });

        Optional<TransactionResponseDTO> response =
                transactionService.createInWallet(
                        10L,
                        creationRequest(10L, category.getId()),
                        requester
                );

        assertTrue(response.isPresent());
        assertEquals(100L, response.get().id());
        assertEquals(10L, response.get().walletId());
        assertEquals(category.getId(), response.get().categoryId());
        assertEquals(requester.getId(), response.get().createdById());
        assertEquals("Compra compartilhada", response.get().description());
        assertNotNull(response.get().createdAt());

        ArgumentCaptor<Transaction> captor =
                ArgumentCaptor.forClass(Transaction.class);

        verify(transactionRepository).save(captor.capture());

        Transaction savedTransaction = captor.getValue();

        assertSame(wallet, savedTransaction.getWallet());
        assertSame(category, savedTransaction.getCategory());
        assertSame(requester, savedTransaction.getCreatedBy());
    }

    @Test
    void shouldRejectDifferentWalletIdBeforeAccessingRepositories() {

        TransactionCreationDTO request =
                creationRequest(11L, 30L);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> transactionService.createInWallet(
                        10L,
                        request,
                        editor
                )
        );

        assertEquals(
                "A carteira da URL deve corresponder à carteira informada na transação",
                exception.getMessage()
        );

        verifyNoInteractions(
                walletMemberRepository,
                categoryRepository,
                transactionRepository
        );
    }

    @Test
    void shouldRejectCreationByViewer() {

        WalletMember membership =
                createMembership(viewer, WalletRole.VIEWER);

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, 5L
        )).thenReturn(Optional.of(membership));

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> transactionService.createInWallet(
                        10L,
                        creationRequest(10L, 20L),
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
                transactionService.createInWallet(
                        10L,
                        creationRequest(10L, 20L),
                        outsider
                );

        assertTrue(response.isEmpty());

        verifyNoInteractions(
                categoryRepository,
                transactionRepository
        );
    }

    @Test
    void shouldRejectCategoryBelongingToAnotherUser() {

        WalletMember membership =
                createMembership(editor, WalletRole.EDITOR);

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, 4L
        )).thenReturn(Optional.of(membership));

        when(categoryRepository.findByIdAndUser_Id(
                20L, 4L
        )).thenReturn(Optional.empty());

        Optional<TransactionResponseDTO> response =
                transactionService.createInWallet(
                        10L,
                        creationRequest(10L, 20L),
                        editor
                );

        assertTrue(response.isEmpty());

        verify(transactionRepository, never())
                .save(any(Transaction.class));
    }

    @ParameterizedTest
    @EnumSource(WalletRole.class)
    void shouldListTransactionsForEveryMemberRole(
            WalletRole role) {

        User requester = getUserForRole(role);

        WalletMember membership =
                createMembership(requester, role);

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L,
                requester.getId()
        )).thenReturn(Optional.of(membership));

        when(transactionRepository.findByWallet_Id(10L))
                .thenReturn(List.of(existingTransaction()));

        Optional<List<TransactionResponseDTO>> response =
                transactionService.listByWallet(
                        10L,
                        requester
                );

        assertTrue(response.isPresent());
        assertEquals(1, response.get().size());
        assertEquals(100L, response.get().get(0).id());
        assertEquals(10L, response.get().get(0).walletId());
        assertEquals(3L, response.get().get(0).createdById());

        verify(transactionRepository).findByWallet_Id(10L);
    }

    @Test
    void shouldReturnEmptyListForWalletWithoutTransactions() {

        WalletMember membership =
                createMembership(viewer, WalletRole.VIEWER);

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, 5L
        )).thenReturn(Optional.of(membership));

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

    @Test
    void shouldNotListTransactionsFromDifferentWallet() {

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                11L, 4L
        )).thenReturn(Optional.empty());

        Optional<List<TransactionResponseDTO>> response =
                transactionService.listByWallet(
                        11L,
                        editor
                );

        assertTrue(response.isEmpty());

        verify(transactionRepository, never())
                .findByWallet_Id(11L);
    }

    @Test
    void shouldRejectInvalidOwnerMembership() {

        WalletMember membership =
                createMembership(editor, WalletRole.OWNER);

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, 4L
        )).thenReturn(Optional.of(membership));

        assertThrows(
                AccessDeniedException.class,
                () -> transactionService.createInWallet(
                        10L,
                        creationRequest(10L, 30L),
                        editor
                )
        );

        verifyNoInteractions(
                categoryRepository,
                transactionRepository
        );
    }

    private User createUser(Long id) {

        User user = new User();
        user.setId(id);

        return user;
    }

    private Category createCategory(
            Long id,
            User user) {

        Category category = new Category();

        category.setId(id);
        category.setUser(user);
        category.setType(TransactionType.EXPENSE);

        return category;
    }

    private WalletMember createMembership(
            User user,
            WalletRole role) {

        WalletMember membership = new WalletMember();

        membership.setWallet(wallet);
        membership.setUser(user);
        membership.setRole(role);

        return membership;
    }

    private User getUserForRole(WalletRole role) {

        return switch (role) {
            case OWNER -> owner;
            case EDITOR -> editor;
            case VIEWER -> viewer;
        };
    }

    private TransactionCreationDTO creationRequest(
            Long walletId,
            Long categoryId) {

        return new TransactionCreationDTO(
                "  Compra compartilhada  ",
                new BigDecimal("189.90"),
                TransactionType.EXPENSE,
                LocalDate.of(2026, 12, 2),
                walletId,
                categoryId
        );
    }

    private Transaction existingTransaction() {

        Transaction transaction = new Transaction();

        transaction.setId(100L);
        transaction.setDescription("Compra compartilhada");
        transaction.setAmount(new BigDecimal("189.90"));
        transaction.setType(TransactionType.EXPENSE);
        transaction.setTransactionDate(LocalDate.of(2026, 12, 2));
        transaction.setWallet(wallet);
        transaction.setCategory(ownerCategory);
        transaction.setCreatedBy(owner);
        transaction.setCreatedAt(
                LocalDateTime.of(2026, 12, 2, 10, 0)
        );

        return transaction;
    }
}
