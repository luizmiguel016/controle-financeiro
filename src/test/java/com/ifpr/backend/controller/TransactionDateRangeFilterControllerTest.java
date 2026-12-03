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
import com.ifpr.backend.dto.TransactionResponseDTO;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.service.TransactionService;

@WebMvcTest(controllers = WalletTransactionController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(ApiVersioningConfig.class)
class TransactionDateRangeFilterControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TransactionService transactionService;

    @Test
    void shouldReturnTransactionsFilteredByDateRange()
            throws Exception {

        TransactionResponseDTO transaction = transactionResponse();

        when(transactionService.listByWallet(
                eq(10L),
                isNull(),
                eq("2026-12-01"),
                eq("2026-12-31"),
                nullable(User.class)
        )).thenReturn(Optional.of(List.of(transaction)));

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
                        .param("startDate", "2026-12-01")
                        .param("endDate", "2026-12-31")
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(100))
                .andExpect(
                        jsonPath("$[0].transactionDate")
                                .value("2026-12-03")
                );
    }

    @Test
    void shouldCombineTypeAndDateFilters()
            throws Exception {

        when(transactionService.listByWallet(
                eq(10L),
                eq("EXPENSE"),
                eq("2026-12-01"),
                eq("2026-12-31"),
                nullable(User.class)
        )).thenReturn(
                Optional.of(List.of(transactionResponse()))
        );

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
                        .param("type", "EXPENSE")
                        .param("startDate", "2026-12-01")
                        .param("endDate", "2026-12-31")
        )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$[0].type").value("EXPENSE")
                )
                .andExpect(
                        jsonPath("$[0].walletId").value(10)
                );
    }

    @Test
    void shouldReturnEmptyListWhenNoTransactionsMatch()
            throws Exception {

        when(transactionService.listByWallet(
                eq(10L),
                isNull(),
                eq("2026-12-01"),
                eq("2026-12-31"),
                nullable(User.class)
        )).thenReturn(Optional.of(List.of()));

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
                        .param("startDate", "2026-12-01")
                        .param("endDate", "2026-12-31")
        )
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void shouldReturn404ForInaccessibleWallet()
            throws Exception {

        when(transactionService.listByWallet(
                eq(10L),
                isNull(),
                eq("2026-12-01"),
                eq("2026-12-31"),
                nullable(User.class)
        )).thenReturn(Optional.empty());

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
                        .param("startDate", "2026-12-01")
                        .param("endDate", "2026-12-31")
        )
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturn422ForReversedDateRange()
            throws Exception {

        when(transactionService.listByWallet(
                eq(10L),
                isNull(),
                eq("2026-12-31"),
                eq("2026-12-01"),
                nullable(User.class)
        )).thenThrow(
                new BusinessException(
                        "A data inicial não pode ser posterior à data final"
                )
        );

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
                        .param("startDate", "2026-12-31")
                        .param("endDate", "2026-12-01")
        )
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.message").value(
                                "A data inicial não pode ser posterior à data final"
                        )
                );
    }

    @Test
    void shouldReturn422ForMissingEndDate()
            throws Exception {

        when(transactionService.listByWallet(
                eq(10L),
                isNull(),
                eq("2026-12-01"),
                isNull(),
                nullable(User.class)
        )).thenThrow(
                new BusinessException(
                        "Informe startDate e endDate juntos"
                )
        );

        mockMvc.perform(
                get("/api/v1/wallets/10/transactions")
                        .param("startDate", "2026-12-01")
        )
                .andExpect(status().isUnprocessableEntity());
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
