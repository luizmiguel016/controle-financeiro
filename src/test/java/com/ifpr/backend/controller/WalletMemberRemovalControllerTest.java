package com.ifpr.backend.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import com.ifpr.backend.entity.User;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.exception.ResourceNotFoundException;
import com.ifpr.backend.service.WalletMemberService;

@ExtendWith(MockitoExtension.class)
class WalletMemberRemovalControllerTest {

    @Mock
    private WalletMemberService walletMemberService;

    @InjectMocks
    private WalletMemberController walletMemberController;

    @Test
    void shouldRemoveMemberAndReturn204() {

        User owner = createUser(3L);

        ResponseEntity<Void> response =
                walletMemberController.removeMember(
                        10L,
                        4L,
                        owner
                );

        assertEquals(
                HttpStatus.NO_CONTENT,
                response.getStatusCode()
        );

        assertNull(response.getBody());

        verify(walletMemberService).removeMember(
                10L, 4L, owner
        );
    }

    @Test
    void shouldPropagateAccessDeniedForNonOwner() {

        User editor = createUser(4L);

        org.mockito.Mockito.doThrow(
                new AccessDeniedException(
                        "Somente o proprietário pode remover membros"
                )
        ).when(walletMemberService)
                .removeMember(10L, 5L, editor);

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> walletMemberController.removeMember(
                        10L, 5L, editor
                )
        );

        assertEquals(
                "Somente o proprietário pode remover membros",
                exception.getMessage()
        );

        verify(walletMemberService).removeMember(
                10L, 5L, editor
        );
    }

    @Test
    void shouldPropagateNotFoundForMissingMember() {

        User owner = createUser(3L);

        org.mockito.Mockito.doThrow(
                new ResourceNotFoundException(
                        "Membro não encontrado nesta carteira"
                )
        ).when(walletMemberService)
                .removeMember(10L, 99L, owner);

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> walletMemberController.removeMember(
                        10L, 99L, owner
                )
        );

        assertEquals(
                "Membro não encontrado nesta carteira",
                exception.getMessage()
        );

        verify(walletMemberService).removeMember(
                10L, 99L, owner
        );
    }

    @Test
    void shouldPropagateBusinessRuleWhenRemovingOwner() {

        User owner = createUser(3L);

        org.mockito.Mockito.doThrow(
                new BusinessException(
                        "Não é possível remover o proprietário da carteira"
                )
        ).when(walletMemberService)
                .removeMember(10L, 3L, owner);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> walletMemberController.removeMember(
                        10L, 3L, owner
                )
        );

        assertEquals(
                "Não é possível remover o proprietário da carteira",
                exception.getMessage()
        );

        verify(walletMemberService).removeMember(
                10L, 3L, owner
        );
    }

    private User createUser(Long id) {

        User user = new User();
        user.setId(id);

        return user;
    }
}
