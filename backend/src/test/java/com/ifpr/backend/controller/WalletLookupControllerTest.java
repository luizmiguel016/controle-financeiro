package com.ifpr.backend.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.ifpr.backend.dto.WalletResponseDTO;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.service.WalletService;

@ExtendWith(MockitoExtension.class)
class WalletLookupControllerTest {

    @Mock
    private WalletService walletService;

    @InjectMocks
    private WalletController walletController;

    @Test
    void shouldReturn200WhenMemberCanAccessWallet() {

        User requester = new User();
        requester.setId(4L);

        WalletResponseDTO wallet =
                new WalletResponseDTO(
                        10L,
                        "Despesas Compartilhadas",
                        3L,
                        LocalDateTime.now()
                );

        when(walletService.findAccessibleById(
                10L, requester
        )).thenReturn(Optional.of(wallet));

        ResponseEntity<WalletResponseDTO> response =
                walletController.findById(
                        10L,
                        requester
                );

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertSame(wallet, response.getBody());

        verify(walletService).findAccessibleById(
                10L,
                requester
        );
    }

    @Test
    void shouldReturn404WhenWalletIsNotAccessible() {

        User outsider = new User();
        outsider.setId(6L);

        when(walletService.findAccessibleById(
                10L, outsider
        )).thenReturn(Optional.empty());

        ResponseEntity<WalletResponseDTO> response =
                walletController.findById(
                        10L,
                        outsider
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                response.getStatusCode()
        );

        assertNull(response.getBody());

        verify(walletService).findAccessibleById(
                10L,
                outsider
        );
    }
}
