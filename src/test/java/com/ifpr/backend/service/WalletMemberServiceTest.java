package com.ifpr.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ifpr.backend.dto.WalletMemberResponseDTO;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.entity.Wallet;
import com.ifpr.backend.entity.WalletMember;
import com.ifpr.backend.entity.WalletRole;
import com.ifpr.backend.repository.UserRepository;
import com.ifpr.backend.repository.WalletMemberRepository;

@ExtendWith(MockitoExtension.class)
class WalletMemberServiceTest {

    @Mock
    private WalletMemberRepository walletMemberRepository;

    @Mock
    private UserRepository userRepository;

    private WalletMemberService walletMemberService;

    @BeforeEach
    void setUp() {
        walletMemberService = new WalletMemberService(
                walletMemberRepository,
                userRepository
        );
    }

    @Test
    void shouldListMembersWhenRequesterIsOwner() {

        User owner = createUser(
                3L, "Proprietário", "owner@example.com"
        );

        User editor = createUser(
                4L, "Editor", "editor@example.com"
        );

        User viewer = createUser(
                5L, "Visualizador", "viewer@example.com"
        );

        Wallet wallet = createWallet(10L, owner);

        WalletMember ownerMember = createMember(
                100L, wallet, owner, WalletRole.OWNER
        );

        WalletMember editorMember = createMember(
                101L, wallet, editor, WalletRole.EDITOR
        );

        WalletMember viewerMember = createMember(
                102L, wallet, viewer, WalletRole.VIEWER
        );

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 3L))
                .thenReturn(Optional.of(ownerMember));

        when(walletMemberRepository.findByWallet_Id(10L))
                .thenReturn(List.of(
                        ownerMember, editorMember, viewerMember
                ));

        Optional<List<WalletMemberResponseDTO>> result =
                walletMemberService.listMembers(10L, owner);

        assertTrue(result.isPresent());
        assertEquals(3, result.get().size());

        WalletMemberResponseDTO first = result.get().get(0);

        assertEquals(100L, first.id());
        assertEquals(10L, first.walletId());
        assertEquals(3L, first.userId());
        assertEquals("Proprietário", first.userName());
        assertEquals("owner@example.com", first.userEmail());
        assertEquals(WalletRole.OWNER, first.role());
        assertEquals(
                LocalDateTime.of(2026, 12, 2, 10, 30),
                first.joinedAt()
        );

        WalletMemberResponseDTO second = result.get().get(1);
        assertEquals(4L, second.userId());
        assertEquals(WalletRole.EDITOR, second.role());

        WalletMemberResponseDTO third = result.get().get(2);
        assertEquals(5L, third.userId());
        assertEquals(WalletRole.VIEWER, third.role());

        verify(walletMemberRepository)
                .findByWallet_IdAndUser_Id(10L, 3L);

        verify(walletMemberRepository).findByWallet_Id(10L);
    }

    @Test
    void shouldAllowEditorToListMembers() {

        User owner = createUser(
                3L, "Proprietário", "owner@example.com"
        );

        User editor = createUser(
                4L, "Editor", "editor@example.com"
        );

        Wallet wallet = createWallet(10L, owner);

        WalletMember ownerMember = createMember(
                100L, wallet, owner, WalletRole.OWNER
        );

        WalletMember editorMember = createMember(
                101L, wallet, editor, WalletRole.EDITOR
        );

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 4L))
                .thenReturn(Optional.of(editorMember));

        when(walletMemberRepository.findByWallet_Id(10L))
                .thenReturn(List.of(ownerMember, editorMember));

        Optional<List<WalletMemberResponseDTO>> result =
                walletMemberService.listMembers(10L, editor);

        assertTrue(result.isPresent());
        assertEquals(2, result.get().size());
        assertEquals(
                WalletRole.EDITOR,
                result.get().get(1).role()
        );

        verify(walletMemberRepository)
                .findByWallet_IdAndUser_Id(10L, 4L);

        verify(walletMemberRepository).findByWallet_Id(10L);
    }

    @Test
    void shouldAllowViewerToListMembers() {

        User owner = createUser(
                3L, "Proprietário", "owner@example.com"
        );

        User viewer = createUser(
                5L, "Visualizador", "viewer@example.com"
        );

        Wallet wallet = createWallet(10L, owner);

        WalletMember viewerMember = createMember(
                102L, wallet, viewer, WalletRole.VIEWER
        );

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 5L))
                .thenReturn(Optional.of(viewerMember));

        when(walletMemberRepository.findByWallet_Id(10L))
                .thenReturn(List.of(viewerMember));

        Optional<List<WalletMemberResponseDTO>> result =
                walletMemberService.listMembers(10L, viewer);

        assertTrue(result.isPresent());
        assertEquals(1, result.get().size());
        assertEquals(5L, result.get().get(0).userId());
        assertEquals(
                WalletRole.VIEWER,
                result.get().get(0).role()
        );

        verify(walletMemberRepository)
                .findByWallet_IdAndUser_Id(10L, 5L);

        verify(walletMemberRepository).findByWallet_Id(10L);
    }

    @Test
    void shouldRejectListingForNonMember() {

        User stranger = createUser(
                6L, "Outro usuário", "stranger@example.com"
        );

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 6L))
                .thenReturn(Optional.empty());

        Optional<List<WalletMemberResponseDTO>> result =
                walletMemberService.listMembers(10L, stranger);

        assertTrue(result.isEmpty());

        verify(walletMemberRepository)
                .findByWallet_IdAndUser_Id(10L, 6L);

        verify(walletMemberRepository, never())
                .findByWallet_Id(10L);
    }

    @Test
    void shouldRejectListingForNonexistentWallet() {

        User requester = createUser(
                3L, "Proprietário", "owner@example.com"
        );

        when(walletMemberRepository.findByWallet_IdAndUser_Id(
                99999L, 3L
        )).thenReturn(Optional.empty());

        Optional<List<WalletMemberResponseDTO>> result =
                walletMemberService.listMembers(99999L, requester);

        assertTrue(result.isEmpty());

        verify(walletMemberRepository)
                .findByWallet_IdAndUser_Id(99999L, 3L);

        verify(walletMemberRepository, never())
                .findByWallet_Id(99999L);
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

    private Wallet createWallet(Long id, User owner) {

        Wallet wallet = new Wallet();
        wallet.setId(id);
        wallet.setName("Carteira Compartilhada");
        wallet.setOwner(owner);

        return wallet;
    }

    private WalletMember createMember(
            Long id,
            Wallet wallet,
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
