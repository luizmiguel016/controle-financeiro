package com.ifpr.backend.controller;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.ifpr.backend.config.ApiVersioningConfig;
import com.ifpr.backend.dto.TransactionCreationDTO;
import com.ifpr.backend.dto.TransactionResponseDTO;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.service.TransactionService;

@WebMvcTest(controllers = WalletTransactionController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(ApiVersioningConfig.class)
class WalletTransactionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RequestMappingHandlerMapping handlerMapping;

    @MockitoBean
    private TransactionService transactionService;

    @Test
    void shouldRegisterVersionedWalletTransactionRoutes() {

        boolean versionedRouteExists = isMapped(
                "/api/v1/wallets/{walletId}/transactions"
        );

        boolean oldRouteExists = isMapped(
                "/wallets/{walletId}/transactions"
        );

        assertTrue(versionedRouteExists);
        assertFalse(oldRouteExists);
    }

    @Test
    void shouldListTransactionsForWalletMember()
            throws Exception {

        when(transactionService.listByWallet(
                eq(10L),
                nullable(User.class)
        )).thenReturn(
                Optional.of(List.of(transactionResponse()))
        );

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(100))
                .andExpect(jsonPath("$[0].walletId").value(10))
                .andExpect(jsonPath("$[0].createdById").value(4));
    }

    @Test
    void shouldReturnEmptyListForWalletWithoutTransactions()
            throws Exception {

        when(transactionService.listByWallet(
                eq(10L),
                nullable(User.class)
        )).thenReturn(Optional.of(List.of()));

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
        )
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void shouldReturn404WhenUserCannotListWallet()
            throws Exception {

        when(transactionService.listByWallet(
                eq(10L),
                nullable(User.class)
        )).thenReturn(Optional.empty());

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
        )
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldCreateTransactionInsideWallet()
            throws Exception {

        when(transactionService.createInWallet(
                eq(10L),
                any(TransactionCreationDTO.class),
                nullable(User.class)
        )).thenReturn(Optional.of(transactionResponse()));

        mockMvc.perform(
                post("/api/v1/wallets/10/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validRequestBody(10L))
        )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.walletId").value(10))
                .andExpect(jsonPath("$.categoryId").value(30));
    }

    @Test
    void shouldReturn404WhenCreatingInInaccessibleWallet()
            throws Exception {

        when(transactionService.createInWallet(
                eq(10L),
                any(TransactionCreationDTO.class),
                nullable(User.class)
        )).thenReturn(Optional.empty());

        mockMvc.perform(
                post("/api/v1/wallets/10/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validRequestBody(10L))
        )
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturn403WhenViewerTriesToCreate()
            throws Exception {

        when(transactionService.createInWallet(
                eq(10L),
                any(TransactionCreationDTO.class),
                nullable(User.class)
        )).thenThrow(
                new AccessDeniedException(
                        "Somente proprietário ou editor podem modificar transações"
                )
        );

        mockMvc.perform(
                post("/api/v1/wallets/10/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validRequestBody(10L))
        )
                .andExpect(status().isForbidden())
                .andExpect(
                        jsonPath("$.message").value(
                                "Somente proprietário ou editor podem modificar transações"
                        )
                );
    }

    @Test
    void shouldReturn422ForMismatchedWalletIds()
            throws Exception {

        when(transactionService.createInWallet(
                eq(10L),
                any(TransactionCreationDTO.class),
                nullable(User.class)
        )).thenThrow(
                new BusinessException(
                        "A carteira da URL deve corresponder à carteira informada na transação"
                )
        );

        mockMvc.perform(
                post("/api/v1/wallets/10/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validRequestBody(11L))
        )
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.message").value(
                                "A carteira da URL deve corresponder à carteira informada na transação"
                        )
                );
    }

    @Test
    void shouldReturn400WhenWalletIdIsMissingFromBody()
            throws Exception {

        mockMvc.perform(
                post("/api/v1/wallets/10/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Compra compartilhada",
                                  "amount": 189.90,
                                  "type": "EXPENSE",
                                  "transactionDate": "2026-12-02",
                                  "categoryId": 30
                                }
                                """)
        )
                .andExpect(status().isBadRequest());
    }

    private boolean isMapped(String path) {

        return handlerMapping.getHandlerMethods()
                .keySet()
                .stream()
                .anyMatch(mapping ->
                        mapping.getPatternValues().contains(path)
                );
    }

    private String validRequestBody(Long walletId) {

        return """
                {
                  "description": "Compra compartilhada",
                  "amount": 189.90,
                  "type": "EXPENSE",
                  "transactionDate": "2026-12-02",
                  "walletId": %d,
                  "categoryId": 30
                }
                """.formatted(walletId);
    }

    private TransactionResponseDTO transactionResponse() {

        return new TransactionResponseDTO(
                100L,
                "Compra compartilhada",
                new BigDecimal("189.90"),
                TransactionType.EXPENSE,
                LocalDate.of(2026, 12, 2),
                10L,
                30L,
                4L,
                LocalDateTime.of(2026, 12, 2, 10, 0)
        );
    }
}
