package com.ifpr.backend.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.ifpr.backend.dto.WalletCreationDTO;
import com.ifpr.backend.dto.WalletResponseDTO;
import com.ifpr.backend.dto.WalletUpdateDTO;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.service.WalletService;

@ExtendWith(MockitoExtension.class)
class WalletControllerTest {

    @Mock
    private WalletService walletService;

    @InjectMocks
    private WalletController walletController;

    @Test
    void shouldCreateWalletAndReturn201() {

        User owner = new User();
        owner.setId(3L);

        WalletCreationDTO request =
                new WalletCreationDTO("Despesas da Casa");

        WalletResponseDTO expectedResponse =
                new WalletResponseDTO(
                        1L,
                        "Despesas da Casa",
                        3L,
                        LocalDateTime.now()
                );

        when(walletService.create(request, owner))
                .thenReturn(expectedResponse);

        ResponseEntity<WalletResponseDTO> result =
                walletController.create(request, owner);

        assertEquals(
                HttpStatus.CREATED,
                result.getStatusCode()
        );

        assertSame(expectedResponse, result.getBody());

        verify(walletService).create(request, owner);
    }

    @Test
    void shouldListAccessibleWalletsAndReturn200() {

        User requester = new User();
        requester.setId(4L);

        WalletResponseDTO ownedWallet =
                new WalletResponseDTO(
                        20L,
                        "Carteira Pessoal",
                        4L,
                        LocalDateTime.now()
                );

        WalletResponseDTO sharedWallet =
                new WalletResponseDTO(
                        10L,
                        "Carteira Compartilhada",
                        3L,
                        LocalDateTime.now()
                );

        List<WalletResponseDTO> expectedResponse =
                List.of(ownedWallet, sharedWallet);

        when(walletService.listAccessible(requester))
                .thenReturn(expectedResponse);

        ResponseEntity<List<WalletResponseDTO>> result =
                walletController.list(requester);

        assertEquals(
                HttpStatus.OK,
                result.getStatusCode()
        );

        assertEquals(expectedResponse, result.getBody());
        assertEquals(2, result.getBody().size());

        verify(walletService).listAccessible(requester);
    }

    @Test
    void shouldFindAccessibleWalletAndReturn200() {

        User requester = new User();
        requester.setId(4L);

        WalletResponseDTO wallet =
                new WalletResponseDTO(
                        10L,
                        "Despesas Compartilhadas",
                        3L,
                        LocalDateTime.now()
                );

        when(walletService.findAccessibleById(10L, requester))
                .thenReturn(Optional.of(wallet));

        ResponseEntity<WalletResponseDTO> result =
                walletController.findById(
                        10L,
                        requester
                );

        assertEquals(
                HttpStatus.OK,
                result.getStatusCode()
        );

        assertEquals(wallet, result.getBody());

        verify(walletService).findAccessibleById(
                10L,
                requester
        );
    }

    @Test
    void shouldReturn404WhenWalletIsNotAccessible() {

        User requester = new User();
        requester.setId(6L);

        when(walletService.findAccessibleById(10L, requester))
                .thenReturn(Optional.empty());

        ResponseEntity<WalletResponseDTO> result =
                walletController.findById(
                        10L,
                        requester
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                result.getStatusCode()
        );

        assertNull(result.getBody());

        verify(walletService).findAccessibleById(
                10L,
                requester
        );
    }

    @Test
    void shouldUpdateWalletAndReturn200() {

        User owner = new User();
        owner.setId(3L);

        WalletUpdateDTO request =
                new WalletUpdateDTO("Despesas Familiares");

        WalletResponseDTO expectedResponse =
                new WalletResponseDTO(
                        1L,
                        "Despesas Familiares",
                        3L,
                        LocalDateTime.now()
                );

        when(walletService.updateOwned(
                1L, request, owner
        )).thenReturn(Optional.of(expectedResponse));

        ResponseEntity<WalletResponseDTO> result =
                walletController.update(
                        1L,
                        request,
                        owner
                );

        assertEquals(
                HttpStatus.OK,
                result.getStatusCode()
        );

        assertSame(expectedResponse, result.getBody());

        verify(walletService).updateOwned(
                1L,
                request,
                owner
        );
    }

    @Test
    void shouldReturn404WhenUpdatingInaccessibleWallet() {

        User requester = new User();
        requester.setId(4L);

        WalletUpdateDTO request =
                new WalletUpdateDTO("Nome Alterado");

        when(walletService.updateOwned(
                1L, request, requester
        )).thenReturn(Optional.empty());

        ResponseEntity<WalletResponseDTO> result =
                walletController.update(
                        1L,
                        request,
                        requester
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                result.getStatusCode()
        );

        assertNull(result.getBody());

        verify(walletService).updateOwned(
                1L,
                request,
                requester
        );
    }

    @Test
    void shouldDeleteWalletAndReturn204() {

        User owner = new User();
        owner.setId(3L);

        when(walletService.deleteOwned(1L, owner))
                .thenReturn(true);

        ResponseEntity<Void> result =
                walletController.delete(1L, owner);

        assertEquals(
                HttpStatus.NO_CONTENT,
                result.getStatusCode()
        );

        assertNull(result.getBody());

        verify(walletService).deleteOwned(1L, owner);
    }

    @Test
    void shouldReturn404WhenDeletingInaccessibleWallet() {

        User requester = new User();
        requester.setId(4L);

        when(walletService.deleteOwned(1L, requester))
                .thenReturn(false);

        ResponseEntity<Void> result =
                walletController.delete(
                        1L,
                        requester
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                result.getStatusCode()
        );

        assertNull(result.getBody());

        verify(walletService).deleteOwned(
                1L,
                requester
        );
    }
}
