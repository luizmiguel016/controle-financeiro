package com.ifpr.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.ifpr.backend.dto.WalletMemberResponseDTO;
import com.ifpr.backend.dto.WalletMemberRoleUpdateDTO;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.entity.Wallet;
import com.ifpr.backend.entity.WalletMember;
import com.ifpr.backend.entity.WalletRole;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.exception.ResourceNotFoundException;
import com.ifpr.backend.repository.UserRepository;
import com.ifpr.backend.repository.WalletMemberRepository;

@ExtendWith(MockitoExtension.class)
class WalletMemberRoleUpdateServiceTest {

    @Mock
    private WalletMemberRepository walletMemberRepository;

    @Mock
    private UserRepository userRepository;

    private WalletMemberService walletMemberService;

    private User owner;
    private User editor;
    private User viewer;
    private User outsider;

    private Wallet wallet;

    private WalletMember ownerMembership;
    private WalletMember editorMembership;
    private WalletMember viewerMembership;

    @BeforeEach
    void setUp() {

        walletMemberService = new WalletMemberService(
                walletMemberRepository,
                userRepository
        );

        owner = createUser(3L, "Proprietário", "owner@example.com");
        editor = createUser(4L, "Editor", "editor@example.com");
        viewer = createUser(5L, "Viewer", "viewer@example.com");
        outsider = createUser(6L, "Externo", "outsider@example.com");

        wallet = new Wallet();
        wallet.setId(10L);
        wallet.setName("Carteira Compartilhada");
        wallet.setOwner(owner);

        ownerMembership = createMember(
                100L, owner, WalletRole.OWNER
        );

        editorMembership = createMember(
                101L, editor, WalletRole.EDITOR
        );

        viewerMembership = createMember(
                102L, viewer, WalletRole.VIEWER
        );
    }

    @Test
    void shouldChangeEditorToViewer() {

        allowOwner();

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 4L))
                .thenReturn(Optional.of(editorMembership));

        when(walletMemberRepository.saveAndFlush(editorMembership))
                .thenReturn(editorMembership);

        WalletMemberRoleUpdateDTO request =
                new WalletMemberRoleUpdateDTO(WalletRole.VIEWER);

        WalletMemberResponseDTO response =
                walletMemberService.updateMemberRole(
                        10L, 4L, request, owner
                );

        assertEquals(101L, response.id());
        assertEquals(10L, response.walletId());
        assertEquals(4L, response.userId());
        assertEquals(WalletRole.VIEWER, response.role());

        assertEquals(
                WalletRole.VIEWER,
                editorMembership.getRole()
        );

        assertEquals(
                LocalDateTime.of(2026, 12, 2, 10, 30),
                response.joinedAt()
        );

        verify(walletMemberRepository)
                .saveAndFlush(editorMembership);

        verifyNoInteractions(userRepository);
    }

    @Test
    void shouldChangeViewerToEditor() {

        allowOwner();

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 5L))
                .thenReturn(Optional.of(viewerMembership));

        when(walletMemberRepository.saveAndFlush(viewerMembership))
                .thenReturn(viewerMembership);

        WalletMemberRoleUpdateDTO request =
                new WalletMemberRoleUpdateDTO(WalletRole.EDITOR);

        WalletMemberResponseDTO response =
                walletMemberService.updateMemberRole(
                        10L, 5L, request, owner
                );

        assertEquals(5L, response.userId());
        assertEquals(WalletRole.EDITOR, response.role());
        assertSame(viewer, viewerMembership.getUser());

        verify(walletMemberRepository)
                .saveAndFlush(viewerMembership);
    }

    @Test
    void shouldKeepExistingRoleWithoutSavingAgain() {

        allowOwner();

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 4L))
                .thenReturn(Optional.of(editorMembership));

        WalletMemberRoleUpdateDTO request =
                new WalletMemberRoleUpdateDTO(WalletRole.EDITOR);

        WalletMemberResponseDTO response =
                walletMemberService.updateMemberRole(
                        10L, 4L, request, owner
                );

        assertEquals(WalletRole.EDITOR, response.role());

        verify(walletMemberRepository, never())
                .saveAndFlush(any(WalletMember.class));
    }

    @ParameterizedTest
    @EnumSource(
            value = WalletRole.class,
            names = {"EDITOR", "VIEWER"}
    )
    void shouldRejectRoleChangeByNonOwner(WalletRole requesterRole) {

        User requester =
                requesterRole == WalletRole.EDITOR ? editor : viewer;

        WalletMember requesterMembership =
                requesterRole == WalletRole.EDITOR
                        ? editorMembership
                        : viewerMembership;

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, requester.getId()
        )).thenReturn(Optional.of(requesterMembership));

        WalletMemberRoleUpdateDTO request =
                new WalletMemberRoleUpdateDTO(WalletRole.VIEWER);

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> walletMemberService.updateMemberRole(
                        10L, 6L, request, requester
                )
        );

        assertEquals(
                "Somente o proprietário pode alterar papéis",
                exception.getMessage()
        );

        verify(walletMemberRepository, never())
                .findByWallet_IdAndUser_Id(10L, 6L);

        verify(walletMemberRepository, never())
                .saveAndFlush(any(WalletMember.class));
    }

    @Test
    void shouldRejectRoleChangeByOutsider() {

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 6L))
                .thenReturn(Optional.empty());

        WalletMemberRoleUpdateDTO request =
                new WalletMemberRoleUpdateDTO(WalletRole.VIEWER);

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> walletMemberService.updateMemberRole(
                        10L, 4L, request, outsider
                )
        );

        assertEquals(
                "Carteira não encontrada",
                exception.getMessage()
        );

        verify(walletMemberRepository, never())
                .findByWallet_IdAndUser_Id(10L, 4L);

        verify(walletMemberRepository, never())
                .saveAndFlush(any(WalletMember.class));
    }

    @Test
    void shouldRejectInconsistentOwnerMembership() {

        WalletMember inconsistentMembership =
                createMember(103L, editor, WalletRole.OWNER);

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 4L))
                .thenReturn(Optional.of(inconsistentMembership));

        WalletMemberRoleUpdateDTO request =
                new WalletMemberRoleUpdateDTO(WalletRole.EDITOR);

        assertThrows(
                AccessDeniedException.class,
                () -> walletMemberService.updateMemberRole(
                        10L, 5L, request, editor
                )
        );

        verify(walletMemberRepository, never())
                .saveAndFlush(any(WalletMember.class));
    }

    @Test
    void shouldRejectChangingActualOwnerRole() {

        allowOwner();

        WalletMemberRoleUpdateDTO request =
                new WalletMemberRoleUpdateDTO(WalletRole.VIEWER);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> walletMemberService.updateMemberRole(
                        10L, 3L, request, owner
                )
        );

        assertEquals(
                "Não é possível alterar o papel do proprietário",
                exception.getMessage()
        );

        verify(walletMemberRepository, never())
                .saveAndFlush(any(WalletMember.class));
    }

    @Test
    void shouldRejectAssigningOwnerRole() {

        allowOwner();

        WalletMemberRoleUpdateDTO request =
                new WalletMemberRoleUpdateDTO(WalletRole.OWNER);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> walletMemberService.updateMemberRole(
                        10L, 4L, request, owner
                )
        );

        assertEquals(
                "O novo papel deve ser EDITOR ou VIEWER",
                exception.getMessage()
        );

        verify(walletMemberRepository, never())
                .saveAndFlush(any(WalletMember.class));
    }

    @Test
    void shouldRejectNullRole() {

        allowOwner();

        WalletMemberRoleUpdateDTO request =
                new WalletMemberRoleUpdateDTO(null);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> walletMemberService.updateMemberRole(
                        10L, 4L, request, owner
                )
        );

        assertEquals(
                "O novo papel deve ser EDITOR ou VIEWER",
                exception.getMessage()
        );

        verify(walletMemberRepository, never())
                .saveAndFlush(any(WalletMember.class));
    }

    @Test
    void shouldRejectMemberFromAnotherWallet() {

        allowOwner();

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 7L))
                .thenReturn(Optional.empty());

        WalletMemberRoleUpdateDTO request =
                new WalletMemberRoleUpdateDTO(WalletRole.VIEWER);

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> walletMemberService.updateMemberRole(
                        10L, 7L, request, owner
                )
        );

        assertEquals(
                "Membro não encontrado nesta carteira",
                exception.getMessage()
        );

        verify(walletMemberRepository, never())
                .saveAndFlush(any(WalletMember.class));
    }

    @Test
    void shouldRejectChangingMemberIncorrectlyMarkedAsOwner() {

        allowOwner();

        WalletMember inconsistentMembership =
                createMember(103L, viewer, WalletRole.OWNER);

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 5L))
                .thenReturn(Optional.of(inconsistentMembership));

        WalletMemberRoleUpdateDTO request =
                new WalletMemberRoleUpdateDTO(WalletRole.EDITOR);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> walletMemberService.updateMemberRole(
                        10L, 5L, request, owner
                )
        );

        assertEquals(
                "Não é possível alterar o papel do proprietário",
                exception.getMessage()
        );

        verify(walletMemberRepository, never())
                .saveAndFlush(any(WalletMember.class));
    }

    private void allowOwner() {

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 3L))
                .thenReturn(Optional.of(ownerMembership));
    }

    private User createUser(
            Long id,
            String name,
            String email) {

        User user = new User();
        user.setId(id);
        user.setName(name);
        user.setEmail(email);

        return user;
    }

    private WalletMember createMember(
            Long id,
            User user,
            WalletRole role) {

        WalletMember member = new WalletMember();

        member.setId(id);
        member.setWallet(wallet);
        member.setUser(user);
        member.setRole(role);
        member.setJoinedAt(
                LocalDateTime.of(2026, 12, 2, 10, 30)
        );

        return member;
    }
}
