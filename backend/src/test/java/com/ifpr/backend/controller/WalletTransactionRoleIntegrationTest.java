package com.ifpr.backend.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
        "spring.datasource.url=jdbc:h2:mem:wallet_role_test;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "jwt.expiration=60000"
})
@AutoConfigureMockMvc(addFilters = true)
@Transactional
class WalletTransactionRoleIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private TransactionRepository transactionRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private User owner;
    private User editor;
    private User viewer;
    private User outsider;

    private Wallet sharedWallet;
    private Wallet otherWallet;

    private Category ownerCategory;
    private Category editorCategory;
    private Category viewerCategory;
    private Category outsiderCategory;

    private Transaction existingTransaction;

    @BeforeEach
    void setUp() {

        owner = createUser("owner");
        editor = createUser("editor");
        viewer = createUser("viewer");
        outsider = createUser("outsider");

        sharedWallet = createWallet(
                "Carteira Compartilhada",
                owner
        );

        otherWallet = createWallet(
                "Carteira Externa",
                outsider
        );

        createMembership(sharedWallet, owner, WalletRole.OWNER);
        createMembership(sharedWallet, editor, WalletRole.EDITOR);
        createMembership(sharedWallet, viewer, WalletRole.VIEWER);

        createMembership(otherWallet, outsider, WalletRole.OWNER);

        ownerCategory = createCategory(owner);
        editorCategory = createCategory(editor);
        viewerCategory = createCategory(viewer);
        outsiderCategory = createCategory(outsider);

        existingTransaction = new Transaction();

        existingTransaction.setDescription("Lançamento inicial");
        existingTransaction.setAmount(new BigDecimal("50.00"));
        existingTransaction.setType(TransactionType.EXPENSE);
        existingTransaction.setTransactionDate(
                LocalDate.of(2026, 12, 3)
        );
        existingTransaction.setWallet(sharedWallet);
        existingTransaction.setCategory(ownerCategory);
        existingTransaction.setCreatedBy(owner);
        existingTransaction.setCreatedAt(
                LocalDateTime.of(2026, 12, 3, 10, 0)
        );

        entityManager.persist(existingTransaction);
        entityManager.flush();
    }

    @Test
    void shouldAllowOwnerToCreateTransaction() throws Exception {

        mockMvc.perform(
                post(walletUrl(sharedWallet))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(owner)
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(
                                sharedWallet,
                                ownerCategory,
                                "Compra do proprietário"
                        ))
        )
                .andExpect(status().isCreated())
                .andExpect(
                        jsonPath("$.walletId")
                                .value(sharedWallet.getId())
                )
                .andExpect(
                        jsonPath("$.createdById")
                                .value(owner.getId())
                );

        assertEquals(2L, transactionRepository.count());
    }

    @Test
    void shouldAllowEditorToCreateTransaction() throws Exception {

        mockMvc.perform(
                post(walletUrl(sharedWallet))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(editor)
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(
                                sharedWallet,
                                editorCategory,
                                "Compra do editor"
                        ))
        )
                .andExpect(status().isCreated())
                .andExpect(
                        jsonPath("$.createdById")
                                .value(editor.getId())
                )
                .andExpect(
                        jsonPath("$.categoryId")
                                .value(editorCategory.getId())
                );

        assertEquals(2L, transactionRepository.count());
    }

    @Test
    void shouldAllowViewerToReadTransactions() throws Exception {

        mockMvc.perform(
                get(walletUrl(sharedWallet))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(viewer)
                        )
        )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$[0].id")
                                .value(existingTransaction.getId())
                );

        mockMvc.perform(
                get(transactionUrl(existingTransaction))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(viewer)
                        )
        )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.id")
                                .value(existingTransaction.getId())
                );
    }

    @Test
    void shouldRejectViewerCreation() throws Exception {

        mockMvc.perform(
                post(walletUrl(sharedWallet))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(viewer)
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(
                                sharedWallet,
                                viewerCategory,
                                "Tentativa do visualizador"
                        ))
        )
                .andExpect(status().isForbidden());

        assertEquals(1L, transactionRepository.count());
    }

    @Test
    void shouldRejectViewerUpdate() throws Exception {

        mockMvc.perform(
                put(transactionUrl(existingTransaction))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(viewer)
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(
                                sharedWallet,
                                viewerCategory,
                                "Alteração não autorizada"
                        ))
        )
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldRejectViewerDeletion() throws Exception {

        mockMvc.perform(
                delete(transactionUrl(existingTransaction))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(viewer)
                        )
        )
                .andExpect(status().isForbidden());

        assertTrue(
                transactionRepository.existsById(
                        existingTransaction.getId()
                )
        );
    }

    @Test
    void shouldHideTransactionsFromOutsider() throws Exception {

        mockMvc.perform(
                get(walletUrl(sharedWallet))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(outsider)
                        )
        )
                .andExpect(status().isNotFound());

        mockMvc.perform(
                get(transactionUrl(existingTransaction))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(outsider)
                        )
        )
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectOutsiderCreation() throws Exception {

        mockMvc.perform(
                post(walletUrl(sharedWallet))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(outsider)
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(
                                sharedWallet,
                                outsiderCategory,
                                "Tentativa externa"
                        ))
        )
                .andExpect(status().isNotFound());

        assertEquals(1L, transactionRepository.count());
    }

    @Test
    void shouldRejectOutsiderUpdateAndDeletion() throws Exception {

        mockMvc.perform(
                put(transactionUrl(existingTransaction))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(outsider)
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(
                                sharedWallet,
                                outsiderCategory,
                                "Alteração externa"
                        ))
        )
                .andExpect(status().isNotFound());

        mockMvc.perform(
                delete(transactionUrl(existingTransaction))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(outsider)
                        )
        )
                .andExpect(status().isNotFound());

        assertTrue(
                transactionRepository.existsById(
                        existingTransaction.getId()
                )
        );
    }

    @Test
    void shouldAllowEditorToUpdateTransaction() throws Exception {

        mockMvc.perform(
                put(transactionUrl(existingTransaction))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(editor)
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(
                                sharedWallet,
                                editorCategory,
                                "Lançamento atualizado"
                        ))
        )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.description")
                                .value("Lançamento atualizado")
                )
                .andExpect(
                        jsonPath("$.categoryId")
                                .value(editorCategory.getId())
                );

        entityManager.flush();
        entityManager.clear();

        Transaction updated = transactionRepository.findById(
                existingTransaction.getId()
        ).orElseThrow();

        assertEquals(
                "Lançamento atualizado",
                updated.getDescription()
        );
    }

    @Test
    void shouldAllowOwnerToDeleteTransaction() throws Exception {

        mockMvc.perform(
                delete(transactionUrl(existingTransaction))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(owner)
                        )
        )
                .andExpect(status().isNoContent());

        entityManager.flush();

        assertFalse(
                transactionRepository.existsById(
                        existingTransaction.getId()
                )
        );
    }

    @Test
    void shouldPreventAccessToAnotherWallet() throws Exception {

        mockMvc.perform(
                get(walletUrl(otherWallet))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(owner)
                        )
        )
                .andExpect(status().isNotFound());

        mockMvc.perform(
                get(walletUrl(otherWallet))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(outsider)
                        )
        )
                .andExpect(status().isOk());
    }

    private User createUser(String username) {

        User user = new User();

        user.setName(username);
        user.setEmail(username + "@integration.test");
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

    private void createMembership(
            Wallet wallet,
            User user,
            WalletRole role) {

        WalletMember membership = new WalletMember();

        membership.setWallet(wallet);
        membership.setUser(user);
        membership.setRole(role);

        entityManager.persist(membership);
    }

    private Category createCategory(User user) {

        Category category = new Category();

        category.setName("Despesas");
        category.setType(TransactionType.EXPENSE);
        category.setUser(user);

        entityManager.persist(category);

        return category;
    }

    private String bearer(User user) {

        return "Bearer " + jwtService.generateToken(user);
    }

    private String walletUrl(Wallet wallet) {

        return "/api/v1/wallets/"
                + wallet.getId()
                + "/transactions";
    }

    private String transactionUrl(Transaction transaction) {

        return "/api/v1/transactions/"
                + transaction.getId();
    }

    private String requestBody(
            Wallet wallet,
            Category category,
            String description) {

        return """
                {
                  "description": "%s",
                  "amount": 189.90,
                  "type": "EXPENSE",
                  "transactionDate": "2026-12-03",
                  "walletId": %d,
                  "categoryId": %d
                }
                """.formatted(
                        description,
                        wallet.getId(),
                        category.getId()
                );
    }
}
