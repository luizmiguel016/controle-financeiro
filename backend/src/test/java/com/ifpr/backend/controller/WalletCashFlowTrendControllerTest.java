package com.ifpr.backend.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.ifpr.backend.dto.WalletCashFlowTrendResponseDTO;
import com.ifpr.backend.dto.WalletCashFlowTrendResponseDTO.MonthlyCashFlowDTO;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.service.WalletCashFlowTrendService;

@ExtendWith(MockitoExtension.class)
class WalletCashFlowTrendControllerTest {

    @Mock
    private WalletCashFlowTrendService service;

    @InjectMocks
    private WalletCashFlowTrendController controller;

    @Test
    void shouldReturn200WithTrend() {

        User requester = createUser(3L);

        WalletCashFlowTrendResponseDTO expected =
                new WalletCashFlowTrendResponseDTO(
                        10L,
                        2026,
                        List.of(
                                new MonthlyCashFlowDTO(
                                        1,
                                        new BigDecimal("1000.00"),
                                        new BigDecimal("200.00"),
                                        new BigDecimal("800.00")
                                )
                        )
                );

        when(service.getTrend(10L, "2026", requester))
                .thenReturn(Optional.of(expected));

        ResponseEntity<WalletCashFlowTrendResponseDTO> response =
                controller.getTrend(
                        10L,
                        "2026",
                        requester
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(expected, response.getBody());

        verify(service).getTrend(10L, "2026", requester);
    }

    @Test
    void shouldReturn404ForInaccessibleWallet() {

        User outsider = createUser(6L);

        when(service.getTrend(10L, "2026", outsider))
                .thenReturn(Optional.empty());

        ResponseEntity<WalletCashFlowTrendResponseDTO> response =
                controller.getTrend(
                        10L,
                        "2026",
                        outsider
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                response.getStatusCode()
        );

        assertNull(response.getBody());

        verify(service).getTrend(10L, "2026", outsider);
    }

    @Test
    void shouldPropagateInvalidYearException() {

        User requester = createUser(3L);

        when(service.getTrend(10L, "abc", requester))
                .thenThrow(
                        new BusinessException(
                                "Ano inválido para o relatório"
                        )
                );

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> controller.getTrend(
                        10L,
                        "abc",
                        requester
                )
        );

        assertEquals(
                "Ano inválido para o relatório",
                exception.getMessage()
        );
    }

    private User createUser(Long id) {

        User user = new User();
        user.setId(id);

        return user;
    }
}
