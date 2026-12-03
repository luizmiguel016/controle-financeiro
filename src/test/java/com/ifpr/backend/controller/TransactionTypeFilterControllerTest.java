package com.ifpr.backend.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.verify;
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
import com.ifpr.backend.dto.TransactionResponseDTO;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.service.TransactionService;

@WebMvcTest(controllers = WalletTransactionController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(ApiVersioningConfig.class)
class TransactionTypeFilterControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TransactionService transactionService;

    @Test
    void shouldReturnFilteredIncomeTransactions()
            throws Exception {

        TransactionResponseDTO transaction =
                createTransactionResponse();

        when(transactionService.listByWallet(
                eq(10L),
                eq("INCOME"),
                nullable(User.class)
        )).thenReturn(Optional.of(List.of(transaction)));

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
                        .param("type", "INCOME")
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(100))
                .andExpect(jsonPath("$[0].type").value("INCOME"))
                .andExpect(jsonPath("$[0].walletId").value(10));
    }

    @Test
    void shouldReturnEmptyListForFilteredExpenses()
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
    void shouldPreserveListingWithoutTypeFilter()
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

        verify(transactionService).listByWallet(
                eq(10L),
                nullable(User.class)
        );
    }

    @Test
    void shouldReturn404ForInaccessibleWallet()
            throws Exception {

        when(transactionService.listByWallet(
                eq(10L),
                eq("INCOME"),
                nullable(User.class)
        )).thenReturn(Optional.empty());

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
                        .param("type", "INCOME")
        )
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturn422ForInvalidTransactionType()
            throws Exception {

        when(transactionService.listByWallet(
                eq(10L),
                eq("INVALID"),
                nullable(User.class)
        )).thenThrow(
                new BusinessException(
                        "Tipo de transação inválido: utilize INCOME ou EXPENSE"
                )
        );

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
                        .param("type", "INVALID")
        )
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.message").value(
                                "Tipo de transação inválido: utilize INCOME ou EXPENSE"
                        )
                );
    }

    private TransactionResponseDTO createTransactionResponse() {

        return new TransactionResponseDTO(
                100L,
                "Salário",
                new BigDecimal("150.00"),
                TransactionType.INCOME,
                LocalDate.of(2026, 12, 3),
                10L,
                20L,
                3L,
                LocalDateTime.of(2026, 12, 3, 10, 0)
        );
    }
}
