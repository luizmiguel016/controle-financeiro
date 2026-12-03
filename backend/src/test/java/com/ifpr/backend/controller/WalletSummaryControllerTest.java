package com.ifpr.backend.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.ifpr.backend.dto.WalletSummaryResponseDTO;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.service.WalletSummaryService;

@ExtendWith(MockitoExtension.class)
class WalletSummaryControllerTest {

    @Mock
    private WalletSummaryService walletSummaryService;

    @InjectMocks
    private WalletSummaryController walletSummaryController;

    @Test
    void shouldReturn200WithFinancialSummary() {

        User requester = createUser(3L);

        WalletSummaryResponseDTO expectedResponse =
                new WalletSummaryResponseDTO(
                        10L,
                        new BigDecimal("4500.00"),
                        new BigDecimal("1250.50"),
                        new BigDecimal("3249.50")
                );

        when(walletSummaryService.getSummary(
                10L,
                requester
        )).thenReturn(Optional.of(expectedResponse));

        ResponseEntity<WalletSummaryResponseDTO> response =
                walletSummaryController.getSummary(
                        10L,
                        requester
                );

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertSame(expectedResponse, response.getBody());

        verify(walletSummaryService).getSummary(
                10L,
                requester
        );
    }

    @Test
    void shouldReturn404WhenWalletIsNotAccessible() {

        User outsider = createUser(6L);

        when(walletSummaryService.getSummary(
                10L,
                outsider
        )).thenReturn(Optional.empty());

        ResponseEntity<WalletSummaryResponseDTO> response =
                walletSummaryController.getSummary(
                        10L,
                        outsider
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                response.getStatusCode()
        );

        assertNull(response.getBody());

        verify(walletSummaryService).getSummary(
                10L,
                outsider
        );
    }

    @Test
    void shouldReturn200WithZeroTotals() {

        User requester = createUser(3L);

        WalletSummaryResponseDTO expectedResponse =
                new WalletSummaryResponseDTO(
                        10L,
                        new BigDecimal("0.00"),
                        new BigDecimal("0.00"),
                        new BigDecimal("0.00")
                );

        when(walletSummaryService.getSummary(
                10L,
                requester
        )).thenReturn(Optional.of(expectedResponse));

        ResponseEntity<WalletSummaryResponseDTO> response =
                walletSummaryController.getSummary(
                        10L,
                        requester
                );

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertEquals(
                new BigDecimal("0.00"),
                response.getBody().balance()
        );

        verify(walletSummaryService).getSummary(
                10L,
                requester
        );
    }

    private User createUser(Long id) {

        User user = new User();
        user.setId(id);

        return user;
    }
}
