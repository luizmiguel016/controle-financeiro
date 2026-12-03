package com.ifpr.backend.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.ifpr.backend.config.ApiVersioningConfig;
import com.ifpr.backend.dto.PagedTransactionsResponseDTO;
import com.ifpr.backend.dto.TransactionResponseDTO;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.service.TransactionService;

@WebMvcTest(controllers = WalletTransactionController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(ApiVersioningConfig.class)
class TransactionPaginationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TransactionService transactionService;

    @Test
    void shouldReturnPaginatedResponse() throws Exception {

        PagedTransactionsResponseDTO response =
                new PagedTransactionsResponseDTO(
                        List.of(transactionResponse()),
                        0,
                        2,
                        3L,
                        2,
                        false
                );

        when(transactionService.listByWalletPage(
                eq(10L),
                isNull(),
                isNull(),
                isNull(),
                eq("0"),
                eq("2"),
                isNull(),
                isNull(),
                nullable(User.class)
        )).thenReturn(Optional.of(response));

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
                        .param("page", "0")
                        .param("size", "2")
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(100))
                .andExpect(jsonPath("$.content[0].walletId").value(10))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.last").value(false));
    }

    @Test
    void shouldCombinePaginationWithAllFilters()
            throws Exception {

        PagedTransactionsResponseDTO response =
                new PagedTransactionsResponseDTO(
                        List.of(transactionResponse()),
                        0,
                        10,
                        1L,
                        1,
                        true
                );

        when(transactionService.listByWalletPage(
                eq(10L),
                eq("EXPENSE"),
                eq("2026-12-01"),
                eq("2026-12-31"),
                eq("0"),
                eq("10"),
                eq("amount"),
                eq("ASC"),
                nullable(User.class)
        )).thenReturn(Optional.of(response));

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
                        .param("type", "EXPENSE")
                        .param("startDate", "2026-12-01")
                        .param("endDate", "2026-12-31")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sortBy", "amount")
                        .param("direction", "ASC")
        )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.content[0].type").value("EXPENSE")
                )
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void shouldReturnEmptyPaginatedResult()
            throws Exception {

        PagedTransactionsResponseDTO response =
                new PagedTransactionsResponseDTO(
                        List.of(),
                        0,
                        20,
                        0L,
                        0,
                        true
                );

        when(transactionService.listByWalletPage(
                eq(10L),
                isNull(),
                isNull(),
                isNull(),
                eq("0"),
                isNull(),
                isNull(),
                isNull(),
                nullable(User.class)
        )).thenReturn(Optional.of(response));

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
                        .param("page", "0")
        )
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "content": [],
                          "page": 0,
                          "size": 20,
                          "totalElements": 0,
                          "totalPages": 0,
                          "last": true
                        }
                        """));
    }

    @Test
    void shouldPreserveLegacyListResponse()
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
    void shouldPreserveExistingTypeFilter()
            throws Exception {

        when(transactionService.listByWallet(
                eq(10L),
                eq("EXPENSE"),
                nullable(User.class)
        )).thenReturn(Optional.of(List.of()));

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
                        .param("type", "EXPENSE")
        )
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void shouldReturn404ForInaccessibleWallet()
            throws Exception {

        when(transactionService.listByWalletPage(
                eq(10L),
                isNull(),
                isNull(),
                isNull(),
                eq("0"),
                isNull(),
                isNull(),
                isNull(),
                nullable(User.class)
        )).thenReturn(Optional.empty());

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
                        .param("page", "0")
        )
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturn422ForInvalidPagination()
            throws Exception {

        when(transactionService.listByWalletPage(
                eq(10L),
                isNull(),
                isNull(),
                isNull(),
                eq("abc"),
                isNull(),
                isNull(),
                isNull(),
                nullable(User.class)
        )).thenThrow(
                new BusinessException(
                        "A página deve ser um número inteiro válido"
                )
        );

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
                        .param("page", "abc")
        )
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.message").value(
                                "A página deve ser um número inteiro válido"
                        )
                );
    }

    private TransactionResponseDTO transactionResponse() {

        return new TransactionResponseDTO(
                100L,
                "Compra de mercado",
                new BigDecimal("150.00"),
                TransactionType.EXPENSE,
                LocalDate.of(2026, 12, 3),
                10L,
                20L,
                3L,
                LocalDateTime.of(2026, 12, 3, 10, 0)
        );
    }
}
