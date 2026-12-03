package com.ifpr.backend.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.ifpr.backend.dto.TransactionCreationDTO;
import com.ifpr.backend.entity.Category;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.entity.Wallet;
import com.ifpr.backend.entity.WalletMember;
import com.ifpr.backend.entity.WalletRole;
import com.ifpr.backend.repository.TransactionRepository;
import com.ifpr.backend.security.JwtService;
import com.ifpr.backend.service.TransactionService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:sse_events_test;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "jwt.expiration=60000"
})
@AutoConfigureMockMvc(addFilters = true)
class WalletTransactionEventIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private ObjectMapper objectMapper;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void shouldBroadcastCommittedChangesAndIgnoreRollback()
            throws Exception {

        TransactionTemplate template =
                new TransactionTemplate(transactionManager);

        TestData data = template.execute(status -> {

            User owner = new User();

            owner.setName("Proprietário");
            owner.setEmail("sse-owner@example.com");
            owner.setPasswordHash("test-password-hash");
            owner.setCreatedAt(LocalDateTime.now());

            entityManager.persist(owner);

            Wallet firstWallet = createWallet(
                    "Carteira A",
                    owner
            );

            Wallet secondWallet = createWallet(
                    "Carteira B",
                    owner
            );

            createMembership(firstWallet, owner);
            createMembership(secondWallet, owner);

            Category category = new Category();

            category.setName("Compras");
            category.setType(TransactionType.EXPENSE);
            category.setUser(owner);

            entityManager.persist(category);
            entityManager.flush();

            return new TestData(
                    owner,
                    firstWallet.getId(),
                    secondWallet.getId(),
                    category.getId()
            );
        });

        assertNotNull(data);

        String authorization =
                "Bearer " + jwtService.generateToken(data.owner());

        MvcResult firstStream = openStream(
                data.firstWalletId(),
                authorization
        );

        MvcResult secondStream = openStream(
                data.secondWalletId(),
                authorization
        );

        assertTrue(
                firstStream.getResponse()
                        .getContentAsString()
                        .contains("event:connected")
        );

        assertTrue(
                secondStream.getResponse()
                        .getContentAsString()
                        .contains("event:connected")
        );

        // 1. Criar transação na primeira carteira.

        MvcResult creation = mockMvc.perform(
                post(walletUrl(data.firstWalletId()))
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                authorization
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(
                                data.firstWalletId(),
                                data.categoryId(),
                                "Compra inicial"
                        ))
        )
                .andExpect(status().isCreated())
                .andExpect(
                        jsonPath("$.walletId")
                                .value(data.firstWalletId())
                )
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(
                creation.getResponse().getContentAsString()
        );

        long transactionId = createdJson.get("id").asLong();

        assertContainsEvent(
                firstStream,
                "CREATED",
                data.firstWalletId(),
                transactionId
        );

        assertFalse(
                secondStream.getResponse()
                        .getContentAsString()
                        .contains("\"action\":\"CREATED\"")
        );

        // 2. Transferir a transação para a segunda carteira.

        mockMvc.perform(
                put("/api/v1/transactions/{id}", transactionId)
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                authorization
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(
                                data.secondWalletId(),
                                data.categoryId(),
                                "Compra transferida"
                        ))
        )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.walletId")
                                .value(data.secondWalletId())
                );

        assertContainsEvent(
                firstStream,
                "UPDATED",
                data.firstWalletId(),
                transactionId
        );

        assertContainsEvent(
                secondStream,
                "UPDATED",
                data.secondWalletId(),
                transactionId
        );

        // 3. Excluir da segunda carteira.

        mockMvc.perform(
                delete("/api/v1/transactions/{id}", transactionId)
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                authorization
                        )
        )
                .andExpect(status().isNoContent());

        assertContainsEvent(
                secondStream,
                "DELETED",
                data.secondWalletId(),
                transactionId
        );

        assertFalse(
                firstStream.getResponse()
                        .getContentAsString()
                        .contains("\"action\":\"DELETED\"")
        );

        assertEquals(0L, transactionRepository.count());

        // 4. Criar uma transação e provocar rollback.

        String streamBeforeRollback =
                firstStream.getResponse().getContentAsString();

        template.executeWithoutResult(status -> {

            transactionService.create(
                    new TransactionCreationDTO(
                            "Operação revertida",
                            new BigDecimal("10.00"),
                            TransactionType.EXPENSE,
                            LocalDate.of(2026, 12, 3),
                            data.firstWalletId(),
                            data.categoryId()
                    ),
                    data.owner()
            );

            status.setRollbackOnly();
        });

        assertEquals(
                streamBeforeRollback,
                firstStream.getResponse().getContentAsString()
        );

        assertEquals(0L, transactionRepository.count());
    }

    private MvcResult openStream(
            Long walletId,
            String authorization) throws Exception {

        return mockMvc.perform(
                get(walletUrl(walletId) + "/stream")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                authorization
                        )
                        .accept(MediaType.TEXT_EVENT_STREAM)
        )
                .andExpect(status().isOk())
                .andExpect(request().asyncStarted())
                .andReturn();
    }

    private void assertContainsEvent(
            MvcResult stream,
            String action,
            Long walletId,
            long transactionId) throws Exception {

        String content =
                stream.getResponse().getContentAsString();

        assertTrue(
                content.contains("event:transaction-changed"),
                content
        );

        assertTrue(
                content.contains("\"action\":\"" + action + "\""),
                content
        );

        assertTrue(
                content.contains("\"walletId\":" + walletId),
                content
        );

        assertTrue(
                content.contains("\"transactionId\":" + transactionId),
                content
        );
    }

    private Wallet createWallet(
            String name,
            User owner) {

        Wallet wallet = new Wallet();

        wallet.setName(name);
        wallet.setOwner(owner);
        wallet.setCreatedAt(LocalDateTime.now());

        entityManager.persist(wallet);

        return wallet;
    }

    private void createMembership(
            Wallet wallet,
            User user) {

        WalletMember membership = new WalletMember();

        membership.setWallet(wallet);
        membership.setUser(user);
        membership.setRole(WalletRole.OWNER);

        entityManager.persist(membership);
    }

    private String walletUrl(Long walletId) {

        return "/api/v1/wallets/"
                + walletId
                + "/transactions";
    }

    private String requestBody(
            Long walletId,
            Long categoryId,
            String description) {

        return """
                {
                  "description": "%s",
                  "amount": 100.00,
                  "type": "EXPENSE",
                  "transactionDate": "2026-12-03",
                  "walletId": %d,
                  "categoryId": %d
                }
                """.formatted(
                        description,
                        walletId,
                        categoryId
                );
    }

    private record TestData(
            User owner,
            Long firstWalletId,
            Long secondWalletId,
            Long categoryId
    ) {
    }
}
