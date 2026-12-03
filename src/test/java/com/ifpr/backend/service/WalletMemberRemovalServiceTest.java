package com.ifpr.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.ifpr.backend.entity.User;
import com.ifpr.backend.entity.Wallet;
import com.ifpr.backend.entity.WalletMember;
import com.ifpr.backend.entity.WalletRole;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.exception.ResourceNotFoundException;
import com.ifpr.backend.repository.UserRepository;
import com.ifpr.backend.repository.WalletMemberRepository;

@ExtendWith(MockitoExtension.class)
class WalletMemberRemovalServiceTest {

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

        owner = createUser(3L, "Proprietário");
        editor = createUser(4L, "Editor");
        viewer = createUser(5L, "Viewer");
        outsider = createUser(6L, "Externo");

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

    @ParameterizedTest
    @EnumSource(
            value = WalletRole.class,
            names = {"EDITOR", "VIEWER"}
    )
    void shouldRemoveEditorOrViewerWhenRequesterIsOwner(
            WalletRole targetRole) {

        allowOwner();

        WalletMember target =
                targetRole == WalletRole.EDITOR
                        ? editorMembership
                        : viewerMembership;

        Long targetUserId = target.getUser().getId();

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, targetUserId
        )).thenReturn(Optional.of(target));

        walletMemberService.removeMember(
                10L,
                targetUserId,
                owner
        );

        InOrder executionOrder = inOrder(walletMemberRepository);

        executionOrder.verify(walletMemberRepository)
                .delete(target);

        executionOrder.verify(walletMemberRepository)
                .flush();

        verifyNoInteractions(userRepository);
    }

    @ParameterizedTest
    @EnumSource(
            value = WalletRole.class,
            names = {"EDITOR", "VIEWER"}
    )
    void shouldRejectRemovalByNonOwnerMember(
            WalletRole requesterRole) {

        User requester =
                requesterRole == WalletRole.EDITOR
                        ? editor
                        : viewer;

        WalletMember requesterMembership =
                requesterRole == WalletRole.EDITOR
                        ? editorMembership
                        : viewerMembership;

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, requester.getId()
        )).thenReturn(Optional.of(requesterMembership));

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> walletMemberService.removeMember(
                        10L,
                        6L,
                        requester
                )
        );

        assertEquals(
                "Somente o proprietário pode remover membros",
                exception.getMessage()
        );

        verify(walletMemberRepository, never())
                .findByWallet_IdAndUser_Id(10L, 6L);

        verifyNoDeletion();
    }

    @Test
    void shouldRejectRemovalByUserOutsideWallet() {

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, 6L
        )).thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> walletMemberService.removeMember(
                        10L,
                        4L,
                        outsider
                )
        );

        assertEquals(
                "Carteira não encontrada",
                exception.getMessage()
        );

        verify(walletMemberRepository, never())
                .findByWallet_IdAndUser_Id(10L, 4L);

        verifyNoDeletion();
    }

    @Test
    void shouldRejectInconsistentOwnerMembership() {

        WalletMember inconsistentMembership = createMember(
                103L,
                editor,
                WalletRole.OWNER
        );

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, 4L
        )).thenReturn(Optional.of(inconsistentMembership));

        assertThrows(
                AccessDeniedException.class,
                () -> walletMemberService.removeMember(
                        10L,
                        5L,
                        editor
                )
        );

        verifyNoDeletion();
    }

    @Test
    void shouldRejectRemovalOfActualOwner() {

        allowOwner();

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> walletMemberService.removeMember(
                        10L,
                        3L,
                        owner
                )
        );

        assertEquals(
                "Não é possível remover o proprietário da carteira",
                exception.getMessage()
        );

        verifyNoDeletion();
    }

    @Test
    void shouldRejectRemovalOfMemberIncorrectlyMarkedAsOwner() {

        allowOwner();

        viewerMembership.setRole(WalletRole.OWNER);

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, 5L
        )).thenReturn(Optional.of(viewerMembership));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> walletMemberService.removeMember(
                        10L,
                        5L,
                        owner
                )
        );

        assertEquals(
                "Não é possível remover o proprietário da carteira",
                exception.getMessage()
        );

        verifyNoDeletion();
    }

    @Test
    void shouldRejectRemovalOfNonexistentMember() {

        allowOwner();

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, 99L
        )).thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> walletMemberService.removeMember(
                        10L,
                        99L,
                        owner
                )
        );

        assertEquals(
                "Membro não encontrado nesta carteira",
                exception.getMessage()
        );

        verifyNoDeletion();
    }

    @Test
    void shouldNotRemoveMemberFromAnotherWallet() {

        allowOwner();

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, 7L
        )).thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> walletMemberService.removeMember(
                        10L,
                        7L,
                        owner
                )
        );

        verifyNoDeletion();
    }

    @Test
    void shouldRejectSecondRemovalAfterMemberWasDeleted() {

        allowOwner();

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, 4L
        ))
                .thenReturn(Optional.of(editorMembership))
                .thenReturn(Optional.empty());

        walletMemberService.removeMember(10L, 4L, owner);

        assertThrows(
                ResourceNotFoundException.class,
                () -> walletMemberService.removeMember(
                        10L,
                        4L,
                        owner
                )
        );

        verify(walletMemberRepository, times(1))
                .delete(editorMembership);

        verify(walletMemberRepository, times(1))
                .flush();
    }

    private void allowOwner() {

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, 3L
        )).thenReturn(Optional.of(ownerMembership));
    }

    private void verifyNoDeletion() {

        verify(walletMemberRepository, never())
                .delete(any(WalletMember.class));

        verify(walletMemberRepository, never())
                .flush();
    }

    private User createUser(Long id, String name) {

        User user = new User();
        user.setId(id);
        user.setName(name);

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

        return member;
    }
}
