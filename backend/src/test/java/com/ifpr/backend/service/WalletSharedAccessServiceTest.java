package com.ifpr.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ifpr.backend.dto.WalletResponseDTO;
import com.ifpr.backend.dto.WalletUpdateDTO;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.entity.Wallet;
import com.ifpr.backend.entity.WalletMember;
import com.ifpr.backend.entity.WalletRole;
import com.ifpr.backend.repository.WalletMemberRepository;
import com.ifpr.backend.repository.WalletRepository;

@ExtendWith(MockitoExtension.class)
class WalletSharedAccessServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private WalletMemberRepository walletMemberRepository;

    private WalletService walletService;

    private User owner;
    private User editor;
    private User viewer;
    private User outsider;

    private Wallet sharedWallet;

    @BeforeEach
    void setUp() {

        walletService = new WalletService(
                walletRepository,
                walletMemberRepository
        );

        owner = createUser(3L, "Proprietário");
        editor = createUser(4L, "Editor");
        viewer = createUser(5L, "Visualizador");
        outsider = createUser(6L, "Externo");

        sharedWallet = createWallet(
                10L,
                "Despesas Compartilhadas",
                owner
        );
    }

    @Test
    void shouldListOwnedAndSharedWalletsWithoutDuplicatingOwner() {

        Wallet personalWallet = createWallet(
                20L,
                "Minha Carteira",
                editor
        );

        WalletMember editorMembership = createMembership(
                sharedWallet,
                editor,
                WalletRole.EDITOR
        );

        WalletMember ownerMembership = createMembership(
                personalWallet,
                editor,
                WalletRole.OWNER
        );

        when(walletMemberRepository.findAccessibleByUserId(4L))
                .thenReturn(List.of(
                        editorMembership,
                        ownerMembership
                ));

        List<WalletResponseDTO> response =
                walletService.listAccessible(editor);

        assertEquals(2, response.size());

        assertEquals(10L, response.get(0).id());
        assertEquals(3L, response.get(0).ownerId());

        assertEquals(20L, response.get(1).id());
        assertEquals(4L, response.get(1).ownerId());

        verify(walletMemberRepository)
                .findAccessibleByUserId(4L);

        verifyNoInteractions(walletRepository);
    }

    @ParameterizedTest
    @EnumSource(WalletRole.class)
    void shouldListWalletForEveryMemberRole(
            WalletRole role) {

        User requester = getUserForRole(role);

        WalletMember membership = createMembership(
                sharedWallet,
                requester,
                role
        );

        when(walletMemberRepository.findAccessibleByUserId(
                requester.getId()
        )).thenReturn(List.of(membership));

        List<WalletResponseDTO> response =
                walletService.listAccessible(requester);

        assertEquals(1, response.size());
        assertEquals(10L, response.get(0).id());
        assertEquals(
                "Despesas Compartilhadas",
                response.get(0).name()
        );

        assertEquals(3L, response.get(0).ownerId());

        verify(walletMemberRepository)
                .findAccessibleByUserId(requester.getId());

        verifyNoInteractions(walletRepository);
    }

    @Test
    void shouldReturnEmptyListWhenUserHasNoMemberships() {

        when(walletMemberRepository.findAccessibleByUserId(6L))
                .thenReturn(List.of());

        List<WalletResponseDTO> response =
                walletService.listAccessible(outsider);

        assertTrue(response.isEmpty());

        verify(walletMemberRepository)
                .findAccessibleByUserId(6L);

        verifyNoInteractions(walletRepository);
    }

    @ParameterizedTest
    @EnumSource(WalletRole.class)
    void shouldFindWalletWhenRequesterHasAnyMemberRole(
            WalletRole role) {

        User requester = getUserForRole(role);

        WalletMember membership = createMembership(
                sharedWallet,
                requester,
                role
        );

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L,
                requester.getId()
        )).thenReturn(Optional.of(membership));

        Optional<WalletResponseDTO> response =
                walletService.findAccessibleById(
                        10L,
                        requester
                );

        assertTrue(response.isPresent());
        assertEquals(10L, response.get().id());
        assertEquals(
                "Despesas Compartilhadas",
                response.get().name()
        );

        assertEquals(3L, response.get().ownerId());
        assertEquals(
                sharedWallet.getCreatedAt(),
                response.get().createdAt()
        );

        verify(walletMemberRepository)
                .findByWallet_IdAndUser_Id(
                        10L,
                        requester.getId()
                );

        verifyNoInteractions(walletRepository);
    }

    @Test
    void shouldHideWalletFromUserOutsideMembership() {

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, 6L
        )).thenReturn(Optional.empty());

        Optional<WalletResponseDTO> response =
                walletService.findAccessibleById(
                        10L,
                        outsider
                );

        assertTrue(response.isEmpty());

        verify(walletMemberRepository)
                .findByWallet_IdAndUser_Id(10L, 6L);

        verifyNoInteractions(walletRepository);
    }

    @Test
    void shouldReturnEmptyForUnknownWallet() {

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                99999L, 3L
        )).thenReturn(Optional.empty());

        Optional<WalletResponseDTO> response =
                walletService.findAccessibleById(
                        99999L,
                        owner
                );

        assertTrue(response.isEmpty());

        verifyNoInteractions(walletRepository);
    }

    @Test
    void shouldNotExposeWalletAfterMembershipRemoval() {

        when(walletMemberRepository.findAccessibleByUserId(4L))
                .thenReturn(List.of());

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                10L, 4L
        )).thenReturn(Optional.empty());

        List<WalletResponseDTO> wallets =
                walletService.listAccessible(editor);

        Optional<WalletResponseDTO> wallet =
                walletService.findAccessibleById(
                        10L,
                        editor
                );

        assertTrue(wallets.isEmpty());
        assertTrue(wallet.isEmpty());

        verify(walletMemberRepository)
                .findAccessibleByUserId(4L);

        verify(walletMemberRepository)
                .findByWallet_IdAndUser_Id(10L, 4L);

        verifyNoInteractions(walletRepository);
    }

    @Test
    void shouldNotAllowEditorToRenameSharedWallet() {

        WalletUpdateDTO request =
                new WalletUpdateDTO("Nome Indevido");

        when(walletRepository.findByIdAndOwner_Id(10L, 4L))
                .thenReturn(Optional.empty());

        Optional<WalletResponseDTO> response =
                walletService.updateOwned(
                        10L,
                        request,
                        editor
                );

        assertTrue(response.isEmpty());

        verify(walletRepository)
                .findByIdAndOwner_Id(10L, 4L);

        verify(walletRepository, never())
                .save(any(Wallet.class));

        verifyNoInteractions(walletMemberRepository);
    }

    @Test
    void shouldNotAllowViewerToDeleteSharedWallet() {

        when(walletRepository.findByIdAndOwner_Id(10L, 5L))
                .thenReturn(Optional.empty());

        boolean deleted =
                walletService.deleteOwned(
                        10L,
                        viewer
                );

        assertFalse(deleted);

        verify(walletRepository)
                .findByIdAndOwner_Id(10L, 5L);

        verify(walletRepository, never())
                .delete(any(Wallet.class));

        verifyNoInteractions(walletMemberRepository);
    }

    private User getUserForRole(WalletRole role) {

        return switch (role) {
            case OWNER -> owner;
            case EDITOR -> editor;
            case VIEWER -> viewer;
        };
    }

    private User createUser(Long id, String name) {

        User user = new User();

        user.setId(id);
        user.setName(name);

        return user;
    }

    private Wallet createWallet(
            Long id,
            String name,
            User owner) {

        Wallet wallet = new Wallet();

        wallet.setId(id);
        wallet.setName(name);
        wallet.setOwner(owner);
        wallet.setCreatedAt(
                LocalDateTime.of(2026, 12, 2, 15, 0)
        );

        return wallet;
    }

    private WalletMember createMembership(
            Wallet wallet,
            User user,
            WalletRole role) {

        WalletMember member = new WalletMember();

        member.setWallet(wallet);
        member.setUser(user);
        member.setRole(role);

        return member;
    }
}
