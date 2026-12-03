package com.ifpr.backend.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
import org.springframework.security.access.AccessDeniedException;

import com.ifpr.backend.dto.WalletMemberCreationDTO;
import com.ifpr.backend.dto.WalletMemberResponseDTO;
import com.ifpr.backend.dto.WalletMemberRoleUpdateDTO;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.entity.WalletRole;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.exception.ResourceNotFoundException;
import com.ifpr.backend.service.WalletMemberService;

@ExtendWith(MockitoExtension.class)
class WalletMemberControllerTest {

    @Mock
    private WalletMemberService walletMemberService;

    @InjectMocks
    private WalletMemberController walletMemberController;

    @Test
    void shouldListWalletMembersAndReturn200() {

        User owner = new User();
        owner.setId(3L);

        WalletMemberResponseDTO ownerMember =
                new WalletMemberResponseDTO(
                        100L,
                        10L,
                        3L,
                        "Proprietário",
                        "owner@example.com",
                        WalletRole.OWNER,
                        LocalDateTime.of(2026, 12, 2, 10, 30)
                );

        WalletMemberResponseDTO editorMember =
                new WalletMemberResponseDTO(
                        101L,
                        10L,
                        4L,
                        "Editor",
                        "editor@example.com",
                        WalletRole.EDITOR,
                        LocalDateTime.of(2026, 12, 2, 11, 0)
                );

        List<WalletMemberResponseDTO> expectedResponse =
                List.of(ownerMember, editorMember);

        when(walletMemberService.listMembers(10L, owner))
                .thenReturn(Optional.of(expectedResponse));

        ResponseEntity<List<WalletMemberResponseDTO>> result =
                walletMemberController.listMembers(10L, owner);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertSame(expectedResponse, result.getBody());
        assertEquals(2, result.getBody().size());

        verify(walletMemberService).listMembers(10L, owner);
    }

    @Test
    void shouldReturn200WhenViewerListsMembers() {

        User viewer = new User();
        viewer.setId(5L);

        WalletMemberResponseDTO viewerMember =
                new WalletMemberResponseDTO(
                        102L,
                        10L,
                        5L,
                        "Visualizador",
                        "viewer@example.com",
                        WalletRole.VIEWER,
                        LocalDateTime.of(2026, 12, 2, 12, 0)
                );

        List<WalletMemberResponseDTO> expectedResponse =
                List.of(viewerMember);

        when(walletMemberService.listMembers(10L, viewer))
                .thenReturn(Optional.of(expectedResponse));

        ResponseEntity<List<WalletMemberResponseDTO>> result =
                walletMemberController.listMembers(10L, viewer);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(expectedResponse, result.getBody());
        assertEquals(
                WalletRole.VIEWER,
                result.getBody().get(0).role()
        );

        verify(walletMemberService).listMembers(10L, viewer);
    }

    @Test
    void shouldReturn404WhenRequesterIsNotMember() {

        User stranger = new User();
        stranger.setId(6L);

        when(walletMemberService.listMembers(10L, stranger))
                .thenReturn(Optional.empty());

        ResponseEntity<List<WalletMemberResponseDTO>> result =
                walletMemberController.listMembers(10L, stranger);

        assertEquals(HttpStatus.NOT_FOUND, result.getStatusCode());
        assertNull(result.getBody());

        verify(walletMemberService).listMembers(10L, stranger);
    }

    @Test
    void shouldReturn404WhenWalletDoesNotExist() {

        User requester = new User();
        requester.setId(3L);

        when(walletMemberService.listMembers(99999L, requester))
                .thenReturn(Optional.empty());

        ResponseEntity<List<WalletMemberResponseDTO>> result =
                walletMemberController.listMembers(
                        99999L,
                        requester
                );

        assertEquals(HttpStatus.NOT_FOUND, result.getStatusCode());
        assertNull(result.getBody());

        verify(walletMemberService)
                .listMembers(99999L, requester);
    }

    @Test
    void shouldAddMemberAndReturn201() {

        User owner = new User();
        owner.setId(3L);

        WalletMemberCreationDTO request =
                new WalletMemberCreationDTO(
                        "editor@example.com",
                        WalletRole.EDITOR
                );

        WalletMemberResponseDTO expectedResponse =
                new WalletMemberResponseDTO(
                        101L,
                        10L,
                        4L,
                        "Editor",
                        "editor@example.com",
                        WalletRole.EDITOR,
                        LocalDateTime.of(2026, 12, 2, 14, 0)
                );

        when(walletMemberService.addMember(10L, request, owner))
                .thenReturn(expectedResponse);

        ResponseEntity<WalletMemberResponseDTO> result =
                walletMemberController.addMember(
                        10L,
                        request,
                        owner
                );

        assertEquals(HttpStatus.CREATED, result.getStatusCode());
        assertSame(expectedResponse, result.getBody());

        verify(walletMemberService).addMember(10L, request, owner);
    }

    @Test
    void shouldPropagateAccessDeniedFromService() {

        User editor = new User();
        editor.setId(4L);

        WalletMemberCreationDTO request =
                new WalletMemberCreationDTO(
                        "viewer@example.com",
                        WalletRole.VIEWER
                );

        when(walletMemberService.addMember(10L, request, editor))
                .thenThrow(new AccessDeniedException(
                        "Somente o proprietário pode adicionar membros"
                ));

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> walletMemberController.addMember(
                        10L,
                        request,
                        editor
                )
        );

        assertEquals(
                "Somente o proprietário pode adicionar membros",
                exception.getMessage()
        );

        verify(walletMemberService).addMember(10L, request, editor);
    }

    @Test
    void shouldUpdateMemberRoleAndReturn200() {

        User owner = new User();
        owner.setId(3L);

        WalletMemberRoleUpdateDTO request =
                new WalletMemberRoleUpdateDTO(WalletRole.VIEWER);

        WalletMemberResponseDTO expectedResponse =
                new WalletMemberResponseDTO(
                        101L,
                        10L,
                        4L,
                        "Editor QA",
                        "editor@example.com",
                        WalletRole.VIEWER,
                        LocalDateTime.of(2026, 12, 2, 15, 0)
                );

        when(walletMemberService.updateMemberRole(
                10L, 4L, request, owner
        )).thenReturn(expectedResponse);

        ResponseEntity<WalletMemberResponseDTO> result =
                walletMemberController.updateMemberRole(
                        10L,
                        4L,
                        request,
                        owner
                );

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertSame(expectedResponse, result.getBody());
        assertEquals(WalletRole.VIEWER, result.getBody().role());

        verify(walletMemberService).updateMemberRole(
                10L, 4L, request, owner
        );
    }

    @Test
    void shouldPropagateAccessDeniedWhenNonOwnerUpdatesRole() {

        User editor = new User();
        editor.setId(4L);

        WalletMemberRoleUpdateDTO request =
                new WalletMemberRoleUpdateDTO(WalletRole.VIEWER);

        when(walletMemberService.updateMemberRole(
                10L, 5L, request, editor
        )).thenThrow(new AccessDeniedException(
                "Somente o proprietário pode alterar papéis"
        ));

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> walletMemberController.updateMemberRole(
                        10L, 5L, request, editor
                )
        );

        assertEquals(
                "Somente o proprietário pode alterar papéis",
                exception.getMessage()
        );

        verify(walletMemberService).updateMemberRole(
                10L, 5L, request, editor
        );
    }

    @Test
    void shouldPropagateNotFoundWhenTargetIsNotMember() {

        User owner = new User();
        owner.setId(3L);

        WalletMemberRoleUpdateDTO request =
                new WalletMemberRoleUpdateDTO(WalletRole.VIEWER);

        when(walletMemberService.updateMemberRole(
                10L, 99L, request, owner
        )).thenThrow(new ResourceNotFoundException(
                "Membro não encontrado nesta carteira"
        ));

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> walletMemberController.updateMemberRole(
                        10L, 99L, request, owner
                )
        );

        assertEquals(
                "Membro não encontrado nesta carteira",
                exception.getMessage()
        );

        verify(walletMemberService).updateMemberRole(
                10L, 99L, request, owner
        );
    }

    @Test
    void shouldPropagateBusinessRuleWhenChangingOwnerRole() {

        User owner = new User();
        owner.setId(3L);

        WalletMemberRoleUpdateDTO request =
                new WalletMemberRoleUpdateDTO(WalletRole.VIEWER);

        when(walletMemberService.updateMemberRole(
                10L, 3L, request, owner
        )).thenThrow(new BusinessException(
                "Não é possível alterar o papel do proprietário"
        ));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> walletMemberController.updateMemberRole(
                        10L, 3L, request, owner
                )
        );

        assertEquals(
                "Não é possível alterar o papel do proprietário",
                exception.getMessage()
        );

        verify(walletMemberService).updateMemberRole(
                10L, 3L, request, owner
        );
    }
}
