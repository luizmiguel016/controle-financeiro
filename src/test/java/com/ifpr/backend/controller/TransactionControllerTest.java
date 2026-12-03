package com.ifpr.backend.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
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
import org.springframework.security.access.AccessDeniedException;

import com.ifpr.backend.dto.TransactionCreationDTO;
import com.ifpr.backend.dto.TransactionResponseDTO;
import com.ifpr.backend.dto.TransactionUpdateDTO;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.service.TransactionService;

@ExtendWith(MockitoExtension.class)
class TransactionControllerTest {

    @Mock
    private TransactionService transactionService;

    @InjectMocks
    private TransactionController transactionController;

    @Test
    void shouldCreateTransactionAndReturn201() {

        User editor = createUser(4L);

        TransactionCreationDTO request = creationRequest();

        TransactionResponseDTO expectedResponse =
                transactionResponse();

        when(transactionService.create(request, editor))
                .thenReturn(Optional.of(expectedResponse));

        ResponseEntity<TransactionResponseDTO> result =
                transactionController.create(
                        request,
                        editor
                );

        assertEquals(
                HttpStatus.CREATED,
                result.getStatusCode()
        );

        assertSame(expectedResponse, result.getBody());

        verify(transactionService).create(
                request,
                editor
        );
    }

    @Test
    void shouldReturn404WhenCreatingInInaccessibleWallet() {

        User outsider = createUser(6L);

        TransactionCreationDTO request = creationRequest();

        when(transactionService.create(request, outsider))
                .thenReturn(Optional.empty());

        ResponseEntity<TransactionResponseDTO> result =
                transactionController.create(
                        request,
                        outsider
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                result.getStatusCode()
        );

        assertNull(result.getBody());

        verify(transactionService).create(
                request,
                outsider
        );
    }

    @Test
    void shouldPropagateAccessDeniedWhenViewerCreatesTransaction() {

        User viewer = createUser(5L);

        TransactionCreationDTO request = creationRequest();

        when(transactionService.create(request, viewer))
                .thenThrow(new AccessDeniedException(
                        "Somente proprietário ou editor podem modificar transações"
                ));

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> transactionController.create(
                        request,
                        viewer
                )
        );

        assertEquals(
                "Somente proprietário ou editor podem modificar transações",
                exception.getMessage()
        );
    }

    @Test
    void shouldListTransactionsForMemberAndReturn200() {

        User viewer = createUser(5L);

        List<TransactionResponseDTO> expectedResponse =
                List.of(transactionResponse());

        when(transactionService.listByWallet(10L, viewer))
                .thenReturn(Optional.of(expectedResponse));

        ResponseEntity<List<TransactionResponseDTO>> result =
                transactionController.list(
                        10L,
                        viewer
                );

        assertEquals(
                HttpStatus.OK,
                result.getStatusCode()
        );

        assertSame(expectedResponse, result.getBody());

        verify(transactionService).listByWallet(
                10L,
                viewer
        );
    }

    @Test
    void shouldReturnEmptyListForWalletWithoutTransactions() {

        User viewer = createUser(5L);

        when(transactionService.listByWallet(10L, viewer))
                .thenReturn(Optional.of(List.of()));

        ResponseEntity<List<TransactionResponseDTO>> result =
                transactionController.list(
                        10L,
                        viewer
                );

        assertEquals(
                HttpStatus.OK,
                result.getStatusCode()
        );

        assertTrue(result.getBody().isEmpty());
    }

    @Test
    void shouldReturn404WhenListingInaccessibleWallet() {

        User outsider = createUser(6L);

        when(transactionService.listByWallet(10L, outsider))
                .thenReturn(Optional.empty());

        ResponseEntity<List<TransactionResponseDTO>> result =
                transactionController.list(
                        10L,
                        outsider
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                result.getStatusCode()
        );

        assertNull(result.getBody());
    }

    @Test
    void shouldFindTransactionForMemberAndReturn200() {

        User viewer = createUser(5L);

        TransactionResponseDTO expectedResponse =
                transactionResponse();

        when(transactionService.findById(100L, viewer))
                .thenReturn(Optional.of(expectedResponse));

        ResponseEntity<TransactionResponseDTO> result =
                transactionController.findById(
                        100L,
                        viewer
                );

        assertEquals(
                HttpStatus.OK,
                result.getStatusCode()
        );

        assertSame(expectedResponse, result.getBody());

        verify(transactionService).findById(
                100L,
                viewer
        );
    }

    @Test
    void shouldReturn404WhenTransactionIsNotAccessible() {

        User outsider = createUser(6L);

        when(transactionService.findById(100L, outsider))
                .thenReturn(Optional.empty());

        ResponseEntity<TransactionResponseDTO> result =
                transactionController.findById(
                        100L,
                        outsider
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                result.getStatusCode()
        );

        assertNull(result.getBody());
    }

    @Test
    void shouldUpdateTransactionAndReturn200() {

        User editor = createUser(4L);

        TransactionUpdateDTO request = updateRequest();

        TransactionResponseDTO expectedResponse =
                new TransactionResponseDTO(
                        100L,
                        "Compra atualizada",
                        new BigDecimal("120.00"),
                        TransactionType.EXPENSE,
                        LocalDate.of(2026, 12, 2),
                        10L,
                        30L,
                        3L,
                        LocalDateTime.of(2026, 12, 1, 10, 0)
                );

        when(transactionService.update(
                100L,
                request,
                editor
        )).thenReturn(Optional.of(expectedResponse));

        ResponseEntity<TransactionResponseDTO> result =
                transactionController.update(
                        100L,
                        request,
                        editor
                );

        assertEquals(
                HttpStatus.OK,
                result.getStatusCode()
        );

        assertSame(expectedResponse, result.getBody());

        assertEquals(3L, result.getBody().createdById());

        assertEquals(
                LocalDateTime.of(2026, 12, 1, 10, 0),
                result.getBody().createdAt()
        );

        verify(transactionService).update(
                100L,
                request,
                editor
        );
    }

    @Test
    void shouldReturn404WhenUpdatingInaccessibleTransaction() {

        User outsider = createUser(6L);

        TransactionUpdateDTO request = updateRequest();

        when(transactionService.update(
                100L,
                request,
                outsider
        )).thenReturn(Optional.empty());

        ResponseEntity<TransactionResponseDTO> result =
                transactionController.update(
                        100L,
                        request,
                        outsider
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                result.getStatusCode()
        );

        assertNull(result.getBody());
    }

    @Test
    void shouldPropagateAccessDeniedWhenViewerUpdates() {

        User viewer = createUser(5L);

        TransactionUpdateDTO request = updateRequest();

        when(transactionService.update(
                100L,
                request,
                viewer
        )).thenThrow(new AccessDeniedException(
                "Somente proprietário ou editor podem modificar transações"
        ));

        assertThrows(
                AccessDeniedException.class,
                () -> transactionController.update(
                        100L,
                        request,
                        viewer
                )
        );
    }

    @Test
    void shouldDeleteTransactionAndReturn204() {

        User editor = createUser(4L);

        when(transactionService.delete(100L, editor))
                .thenReturn(true);

        ResponseEntity<Void> result =
                transactionController.delete(
                        100L,
                        editor
                );

        assertEquals(
                HttpStatus.NO_CONTENT,
                result.getStatusCode()
        );

        assertNull(result.getBody());

        verify(transactionService).delete(
                100L,
                editor
        );
    }

    @Test
    void shouldReturn404WhenDeletingInaccessibleTransaction() {

        User outsider = createUser(6L);

        when(transactionService.delete(100L, outsider))
                .thenReturn(false);

        ResponseEntity<Void> result =
                transactionController.delete(
                        100L,
                        outsider
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                result.getStatusCode()
        );

        assertNull(result.getBody());
    }

    @Test
    void shouldPropagateAccessDeniedWhenViewerDeletes() {

        User viewer = createUser(5L);

        when(transactionService.delete(100L, viewer))
                .thenThrow(new AccessDeniedException(
                        "Somente proprietário ou editor podem modificar transações"
                ));

        assertThrows(
                AccessDeniedException.class,
                () -> transactionController.delete(
                        100L,
                        viewer
                )
        );
    }

    private User createUser(Long id) {

        User user = new User();

        user.setId(id);

        return user;
    }

    private TransactionCreationDTO creationRequest() {

        return new TransactionCreationDTO(
                "Compra no supermercado",
                new BigDecimal("189.90"),
                TransactionType.EXPENSE,
                LocalDate.of(2026, 12, 2),
                10L,
                30L
        );
    }

    private TransactionUpdateDTO updateRequest() {

        return new TransactionUpdateDTO(
                "Compra atualizada",
                new BigDecimal("120.00"),
                TransactionType.EXPENSE,
                LocalDate.of(2026, 12, 2),
                10L,
                30L
        );
    }

    private TransactionResponseDTO transactionResponse() {

        return new TransactionResponseDTO(
                100L,
                "Compra no supermercado",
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
