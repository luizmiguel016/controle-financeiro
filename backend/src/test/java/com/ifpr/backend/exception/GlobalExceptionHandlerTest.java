package com.ifpr.backend.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.security.access.AccessDeniedException;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler =
            new GlobalExceptionHandler();

    @Test
    void shouldReturn404ForMissingResource() {

        ResourceNotFoundException exception =
                new ResourceNotFoundException(
                        "Usuário não encontrado"
                );

        ResponseEntity<ErrorResponse> result =
                handler.handleNotFound(exception);

        assertEquals(
                HttpStatus.NOT_FOUND,
                result.getStatusCode()
        );

        assertNotNull(result.getBody());
        assertEquals(404, result.getBody().status());
        assertEquals(
                "Usuário não encontrado",
                result.getBody().message()
        );
        assertNotNull(result.getBody().timestamp());
    }

    @Test
    void shouldReturn403ForAccessDenied() {

        AccessDeniedException exception =
                new AccessDeniedException(
                        "Somente o proprietário pode adicionar membros"
                );

        ResponseEntity<ErrorResponse> result =
                handler.handleAccessDenied(exception);

        assertEquals(
                HttpStatus.FORBIDDEN,
                result.getStatusCode()
        );

        assertNotNull(result.getBody());
        assertEquals(403, result.getBody().status());
        assertEquals(
                "Somente o proprietário pode adicionar membros",
                result.getBody().message()
        );
    }

    @Test
    void shouldReturn409ForBusinessConflict() {

        ConflictException exception =
                new ConflictException(
                        "Usuário já é membro desta carteira"
                );

        ResponseEntity<ErrorResponse> result =
                handler.handleConflict(exception);

        assertEquals(
                HttpStatus.CONFLICT,
                result.getStatusCode()
        );

        assertNotNull(result.getBody());
        assertEquals(409, result.getBody().status());
        assertEquals(
                "Usuário já é membro desta carteira",
                result.getBody().message()
        );
    }

    @Test
    void shouldReturn409WithoutExposingDatabaseDetails() {

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException(
                        "Duplicate entry in wallet_members"
                );

        ResponseEntity<ErrorResponse> result =
                handler.handleDataIntegrityViolation(exception);

        assertEquals(
                HttpStatus.CONFLICT,
                result.getStatusCode()
        );

        assertNotNull(result.getBody());
        assertEquals(409, result.getBody().status());
        assertEquals(
                "Conflito de integridade dos dados",
                result.getBody().message()
        );
    }

    @Test
    void shouldReturn422ForBusinessRuleViolation() {

        BusinessException exception =
                new BusinessException(
                        "O papel do novo membro deve ser EDITOR ou VIEWER"
                );

        ResponseEntity<ErrorResponse> result =
                handler.handleBusinessException(exception);

        assertEquals(
                HttpStatus.UNPROCESSABLE_ENTITY,
                result.getStatusCode()
        );

        assertNotNull(result.getBody());
        assertEquals(422, result.getBody().status());
        assertEquals(
                "O papel do novo membro deve ser EDITOR ou VIEWER",
                result.getBody().message()
        );
    }

    @Test
    void shouldReturn400ForUnreadableRequest() {

        MockHttpInputMessage inputMessage =
                new MockHttpInputMessage(new byte[0]);

        HttpMessageNotReadableException exception =
                new HttpMessageNotReadableException(
                        "Invalid JSON body",
                        inputMessage
                );

        ResponseEntity<ErrorResponse> result =
                handler.handleUnreadableRequest(exception);

        assertEquals(
                HttpStatus.BAD_REQUEST,
                result.getStatusCode()
        );

        assertNotNull(result.getBody());
        assertEquals(400, result.getBody().status());
        assertEquals(
                "Corpo da requisição inválido",
                result.getBody().message()
        );
    }
}
