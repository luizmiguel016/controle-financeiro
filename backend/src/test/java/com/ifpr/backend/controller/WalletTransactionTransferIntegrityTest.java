package com.ifpr.backend.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.ifpr.backend.entity.Category;
import com.ifpr.backend.entity.Transaction;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.entity.Wallet;
import com.ifpr.backend.entity.WalletMember;
import com.ifpr.backend.entity.WalletRole;
import com.ifpr.backend.repository.TransactionRepository;
import com.ifpr.backend.security.JwtService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:wallet_transfer_test;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "jwt.expiration=60000"
})
@AutoConfigureMockMvc(addFilters = true)
@Transactional
class WalletTransactionTransferIntegrityTest {

    private static final LocalDateTime ORIGINAL_CREATED_AT =
            LocalDateTime.of(2026, 12, 1, 10, 0);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private TransactionRepository transactionRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private User sourceOwner;
    private User destinationOwner;
    private User editor;
    private User viewer;

    private Wallet sourceWallet;
    private Wallet destinationWallet;

    private WalletMember editorDestinationMembership;

    private Category sourceCategory;
    private Category editorExpenseCategory;
    private Category editorIncomeCategory;
    private Category destinationOwnerCategory;
    private Category viewerExpenseCategory;

    private Transaction transaction;

    @BeforeEach
    void setUp() {

        sourceOwner = createUser("source-owner");
        destinationOwner = createUser("destination-owner");
        editor = createUser("editor-transfer");
        viewer = createUser("viewer-transfer");

        sourceWallet = createWallet(
                "Carteira de origem",
                sourceOwner
        );

        destinationWallet = createWallet(
                "Carteira de destino",
                destinationOwner
        );

        createMembership(sourceWallet, sourceOwner, WalletRole.OWNER);
        createMembership(destinationWallet, destinationOwner, WalletRole.OWNER);

        createMembership(sourceWallet, editor, WalletRole.EDITOR);

        editorDestinationMembership = createMembership(
                destinationWallet,
                editor,
                WalletRole.EDITOR
        );

        createMembership(sourceWallet, viewer, WalletRole.VIEWER);
        createMembership(destinationWallet, viewer, WalletRole.EDITOR);

        sourceCategory = createCategory(
                sourceOwner,
                TransactionType.EXPENSE
        );

        editorExpenseCategory = createCategory(
                editor,
                TransactionType.EXPENSE
        );

        editorIncomeCategory = createCategory(
                editor,
                TransactionType.INCOME
        );

        destinationOwnerCategory = createCategory(
                destinationOwner,
                TransactionType.EXPENSE
        );

        viewerExpenseCategory = createCategory(
                viewer,
                TransactionType.EXPENSE
        );

        transaction = new Transaction();

        transaction.setDescription("Lançamento original");
        transaction.setAmount(new BigDecimal("100.00"));
        transaction.setType(TransactionType.EXPENSE);
        transaction.setTransactionDate(LocalDate.of(2026, 12, 1));
        transaction.setWallet(sourceWallet);
        transaction.setCategory(sourceCategory);
        transaction.setCreatedBy(sourceOwner);
        transaction.setCreatedAt(ORIGINAL_CREATED_AT);

        entityManager.persist(transaction);
        entityManager.flush();
    }

    @Test
    void shouldTransferBetweenWalletsWithWritePermission()
            throws Exception {

        mockMvc.perform(
                updateRequest(
                        editor,
                        destinationWallet,
                        editorExpenseCategory
                )
        )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.walletId")
                                .value(destinationWallet.getId())
                )
                .andExpect(
                        jsonPath("$.categoryId")
                                .value(editorExpenseCategory.getId())
                )
                .andExpect(
                        jsonPath("$.createdById")
                                .value(sourceOwner.getId())
                );

        entityManager.flush();
        entityManager.clear();

        Transaction updated = transactionRepository.findById(
                transaction.getId()
        ).orElseThrow();

        assertEquals(
                destinationWallet.getId(),
                updated.getWallet().getId()
        );

        assertEquals(
                editorExpenseCategory.getId(),
                updated.getCategory().getId()
        );

        assertEquals(
                sourceOwner.getId(),
                updated.getCreatedBy().getId()
        );

        assertEquals(
                ORIGINAL_CREATED_AT,
                updated.getCreatedAt()
        );

        assertEquals(1L, transactionRepository.count());
    }

    @Test
    void shouldRejectTransferToViewerOnlyWallet()
            throws Exception {

        editorDestinationMembership.setRole(WalletRole.VIEWER);
        entityManager.flush();

        mockMvc.perform(
                updateRequest(
                        editor,
                        destinationWallet,
                        editorExpenseCategory
                )
        )
                .andExpect(status().isForbidden());

        assertOriginalTransaction();
    }

    @Test
    void shouldRejectTransferWithoutDestinationMembership()
            throws Exception {

        entityManager.remove(editorDestinationMembership);
        entityManager.flush();

        mockMvc.perform(
                updateRequest(
                        editor,
                        destinationWallet,
                        editorExpenseCategory
                )
        )
                .andExpect(status().isNotFound());

        assertOriginalTransaction();
    }

    @Test
    void shouldRejectTransferBySourceViewer()
            throws Exception {

        mockMvc.perform(
                updateRequest(
                        viewer,
                        destinationWallet,
                        viewerExpenseCategory
                )
        )
                .andExpect(status().isForbidden());

        assertOriginalTransaction();
    }

    @Test
    void shouldRejectCategoryBelongingToAnotherUser()
            throws Exception {

        mockMvc.perform(
                updateRequest(
                        editor,
                        destinationWallet,
                        destinationOwnerCategory
                )
        )
                .andExpect(status().isNotFound());

        assertOriginalTransaction();
    }

    @Test
    void shouldRejectCategoryWithIncompatibleType()
            throws Exception {

        mockMvc.perform(
                updateRequest(
                        editor,
                        destinationWallet,
                        editorIncomeCategory
                )
        )
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.message").value(
                                "O tipo da transação deve corresponder ao tipo da categoria"
                        )
                );

        assertOriginalTransaction();
    }

    private void assertOriginalTransaction() {

        Transaction persisted = transactionRepository.findById(
                transaction.getId()
        ).orElseThrow();

        assertEquals(
                sourceWallet.getId(),
                persisted.getWallet().getId()
        );

        assertEquals(
                sourceCategory.getId(),
                persisted.getCategory().getId()
        );

        assertEquals(
                "Lançamento original",
                persisted.getDescription()
        );

        assertEquals(
                sourceOwner.getId(),
                persisted.getCreatedBy().getId()
        );

        assertEquals(ORIGINAL_CREATED_AT, persisted.getCreatedAt());

        assertTrue(
                transactionRepository.existsById(transaction.getId())
        );
    }

    private MockHttpServletRequestBuilder updateRequest(
            User requester,
            Wallet destination,
            Category category) {

        return put(
                "/api/v1/transactions/{id}",
                transaction.getId()
        )
                .header(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + jwtService.generateToken(requester)
                )
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "description": "Lançamento transferido",
                          "amount": 150.00,
                          "type": "EXPENSE",
                          "transactionDate": "2026-12-03",
                          "walletId": %d,
                          "categoryId": %d
                        }
                        """.formatted(
                        destination.getId(),
                        category.getId()
                ));
    }

    private User createUser(String name) {

        User user = new User();

        user.setName(name);
        user.setEmail(name + "@integration.test");
        user.setPasswordHash("test-password-hash");
        user.setCreatedAt(LocalDateTime.now());

        entityManager.persist(user);

        return user;
    }

    private Wallet createWallet(String name, User owner) {

        Wallet wallet = new Wallet();

        wallet.setName(name);
        wallet.setOwner(owner);
        wallet.setCreatedAt(LocalDateTime.now());

        entityManager.persist(wallet);

        return wallet;
    }

    private WalletMember createMembership(
            Wallet wallet,
            User user,
            WalletRole role) {

        WalletMember membership = new WalletMember();

        membership.setWallet(wallet);
        membership.setUser(user);
        membership.setRole(role);

        entityManager.persist(membership);

        return membership;
    }

    private Category createCategory(
            User user,
            TransactionType type) {

        Category category = new Category();

        category.setName("Categoria de teste");
        category.setType(type);
        category.setUser(user);

        entityManager.persist(category);

        return category;
    }
}
