package com.ifpr.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.ifpr.backend.dto.WalletMemberCreationDTO;
import com.ifpr.backend.dto.WalletMemberResponseDTO;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.entity.Wallet;
import com.ifpr.backend.entity.WalletMember;
import com.ifpr.backend.entity.WalletRole;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.exception.ConflictException;
import com.ifpr.backend.exception.ResourceNotFoundException;
import com.ifpr.backend.repository.UserRepository;
import com.ifpr.backend.repository.WalletMemberRepository;

@ExtendWith(MockitoExtension.class)
class WalletMemberInvitationServiceTest {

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
    void shouldAddEditorWhenRequesterIsOwner() {

        User owner = createUser(
                3L, "Proprietário", "owner@example.com"
        );

        User editor = createUser(
                4L, "Editor", "editor@example.com"
        );

        Wallet wallet = createWallet(10L, owner);

        WalletMember ownerMembership = createMember(
                100L, wallet, owner, WalletRole.OWNER
        );

        WalletMemberCreationDTO request =
                new WalletMemberCreationDTO(
                        "  EDITOR@EXAMPLE.COM  ",
                        WalletRole.EDITOR
                );

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 3L))
                .thenReturn(Optional.of(ownerMembership));

        when(userRepository.findByEmailIgnoreCase("editor@example.com"))
                .thenReturn(Optional.of(editor));

        when(walletMemberRepository.saveAndFlush(any(WalletMember.class)))
                .thenAnswer(invocation -> {
                    WalletMember member = invocation.getArgument(0);
                    member.setId(101L);
                    member.onCreate();
                    return member;
                });

        WalletMemberResponseDTO response =
                walletMemberService.addMember(10L, request, owner);

        assertEquals(101L, response.id());
        assertEquals(10L, response.walletId());
        assertEquals(4L, response.userId());
        assertEquals("Editor", response.userName());
        assertEquals("editor@example.com", response.userEmail());
        assertEquals(WalletRole.EDITOR, response.role());
        assertNotNull(response.joinedAt());

        ArgumentCaptor<WalletMember> captor =
                ArgumentCaptor.forClass(WalletMember.class);

        verify(walletMemberRepository).saveAndFlush(captor.capture());

        WalletMember savedMember = captor.getValue();

        assertSame(wallet, savedMember.getWallet());
        assertSame(editor, savedMember.getUser());
        assertEquals(WalletRole.EDITOR, savedMember.getRole());

        verify(walletMemberRepository)
                .findByWallet_IdAndUser_Id(10L, 3L);

        verify(userRepository)
                .findByEmailIgnoreCase("editor@example.com");

        verify(walletMemberRepository)
                .existsByWallet_IdAndUser_Id(10L, 4L);
    }

    @Test
    void shouldAddViewerWhenRequesterIsOwner() {

        User owner = createUser(
                3L, "Proprietário", "owner@example.com"
        );

        User viewer = createUser(
                5L, "Visualizador", "viewer@example.com"
        );

        Wallet wallet = createWallet(10L, owner);

        WalletMember ownerMembership = createMember(
                100L, wallet, owner, WalletRole.OWNER
        );

        WalletMemberCreationDTO request =
                new WalletMemberCreationDTO(
                        "viewer@example.com",
                        WalletRole.VIEWER
                );

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 3L))
                .thenReturn(Optional.of(ownerMembership));

        when(userRepository.findByEmailIgnoreCase("viewer@example.com"))
                .thenReturn(Optional.of(viewer));

        when(walletMemberRepository.saveAndFlush(any(WalletMember.class)))
                .thenAnswer(invocation -> {
                    WalletMember member = invocation.getArgument(0);
                    member.setId(102L);
                    member.onCreate();
                    return member;
                });

        WalletMemberResponseDTO response =
                walletMemberService.addMember(10L, request, owner);

        assertEquals(5L, response.userId());
        assertEquals(WalletRole.VIEWER, response.role());
        assertNotNull(response.joinedAt());

        verify(walletMemberRepository)
                .existsByWallet_IdAndUser_Id(10L, 5L);

        verify(walletMemberRepository)
                .saveAndFlush(any(WalletMember.class));
    }

    @ParameterizedTest
    @EnumSource(
            value = WalletRole.class,
            names = {"EDITOR", "VIEWER"}
    )
    void shouldRejectInvitationByNonOwnerMember(WalletRole role) {

        User owner = createUser(
                3L, "Proprietário", "owner@example.com"
        );

        User requester = createUser(
                4L, "Participante", "member@example.com"
        );

        Wallet wallet = createWallet(10L, owner);

        WalletMember requesterMembership = createMember(
                101L, wallet, requester, role
        );

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 4L))
                .thenReturn(Optional.of(requesterMembership));

        WalletMemberCreationDTO request =
                new WalletMemberCreationDTO(
                        "new@example.com",
                        WalletRole.VIEWER
                );

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> walletMemberService.addMember(
                        10L, request, requester
                )
        );

        assertEquals(
                "Somente o proprietário pode adicionar membros",
                exception.getMessage()
        );

        verifyNoInteractions(userRepository);

        verify(walletMemberRepository, never())
                .saveAndFlush(any(WalletMember.class));
    }

    @Test
    void shouldRejectInvitationByUserOutsideWallet() {

        User stranger = createUser(
                6L, "Externo", "stranger@example.com"
        );

        WalletMemberCreationDTO request =
                new WalletMemberCreationDTO(
                        "new@example.com",
                        WalletRole.EDITOR
                );

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 6L))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> walletMemberService.addMember(
                        10L, request, stranger
                )
        );

        assertEquals(
                "Carteira não encontrada",
                exception.getMessage()
        );

        verifyNoInteractions(userRepository);

        verify(walletMemberRepository, never())
                .saveAndFlush(any(WalletMember.class));
    }

    @Test
    void shouldRejectOwnerRoleWhenRequesterIsNotActualOwner() {

        User actualOwner = createUser(
                3L, "Proprietário", "owner@example.com"
        );

        User requester = createUser(
                4L, "Outro usuário", "other@example.com"
        );

        Wallet wallet = createWallet(10L, actualOwner);

        WalletMember inconsistentMembership = createMember(
                101L, wallet, requester, WalletRole.OWNER
        );

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 4L))
                .thenReturn(Optional.of(inconsistentMembership));

        WalletMemberCreationDTO request =
                new WalletMemberCreationDTO(
                        "new@example.com",
                        WalletRole.EDITOR
                );

        assertThrows(
                AccessDeniedException.class,
                () -> walletMemberService.addMember(
                        10L, request, requester
                )
        );

        verifyNoInteractions(userRepository);

        verify(walletMemberRepository, never())
                .saveAndFlush(any(WalletMember.class));
    }

    @Test
    void shouldRejectInvitationWhenEmailIsNotRegistered() {

        User owner = createUser(
                3L, "Proprietário", "owner@example.com"
        );

        Wallet wallet = createWallet(10L, owner);

        WalletMember ownerMembership = createMember(
                100L, wallet, owner, WalletRole.OWNER
        );

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 3L))
                .thenReturn(Optional.of(ownerMembership));

        when(userRepository.findByEmailIgnoreCase("missing@example.com"))
                .thenReturn(Optional.empty());

        WalletMemberCreationDTO request =
                new WalletMemberCreationDTO(
                        "missing@example.com",
                        WalletRole.EDITOR
                );

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> walletMemberService.addMember(
                        10L, request, owner
                )
        );

        assertEquals(
                "Usuário não encontrado",
                exception.getMessage()
        );

        verify(walletMemberRepository, never())
                .saveAndFlush(any(WalletMember.class));
    }

    @Test
    void shouldRejectDuplicateMembership() {

        User owner = createUser(
                3L, "Proprietário", "owner@example.com"
        );

        User editor = createUser(
                4L, "Editor", "editor@example.com"
        );

        Wallet wallet = createWallet(10L, owner);

        WalletMember ownerMembership = createMember(
                100L, wallet, owner, WalletRole.OWNER
        );

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 3L))
                .thenReturn(Optional.of(ownerMembership));

        when(userRepository.findByEmailIgnoreCase("editor@example.com"))
                .thenReturn(Optional.of(editor));

        when(walletMemberRepository.existsByWallet_IdAndUser_Id(10L, 4L))
                .thenReturn(true);

        WalletMemberCreationDTO request =
                new WalletMemberCreationDTO(
                        "editor@example.com",
                        WalletRole.VIEWER
                );

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> walletMemberService.addMember(
                        10L, request, owner
                )
        );

        assertEquals(
                "Usuário já é membro desta carteira",
                exception.getMessage()
        );

        verify(walletMemberRepository, never())
                .saveAndFlush(any(WalletMember.class));
    }

    @Test
    void shouldRejectInvitationWithOwnerRole() {

        User owner = createUser(
                3L, "Proprietário", "owner@example.com"
        );

        Wallet wallet = createWallet(10L, owner);

        WalletMember ownerMembership = createMember(
                100L, wallet, owner, WalletRole.OWNER
        );

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 3L))
                .thenReturn(Optional.of(ownerMembership));

        WalletMemberCreationDTO request =
                new WalletMemberCreationDTO(
                        "new@example.com",
                        WalletRole.OWNER
                );

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> walletMemberService.addMember(
                        10L, request, owner
                )
        );

        assertEquals(
                "O papel do novo membro deve ser EDITOR ou VIEWER",
                exception.getMessage()
        );

        verifyNoInteractions(userRepository);

        verify(walletMemberRepository, never())
                .saveAndFlush(any(WalletMember.class));
    }

    @Test
    void shouldRejectInvitationWithoutRole() {

        User owner = createUser(
                3L, "Proprietário", "owner@example.com"
        );

        Wallet wallet = createWallet(10L, owner);

        WalletMember ownerMembership = createMember(
                100L, wallet, owner, WalletRole.OWNER
        );

        when(walletMemberRepository.findByWallet_IdAndUser_Id(10L, 3L))
                .thenReturn(Optional.of(ownerMembership));

        WalletMemberCreationDTO request =
                new WalletMemberCreationDTO(
                        "new@example.com",
                        null
                );

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> walletMemberService.addMember(
                        10L, request, owner
                )
        );

        assertEquals(
                "O papel do novo membro deve ser EDITOR ou VIEWER",
                exception.getMessage()
        );

        verifyNoInteractions(userRepository);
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

        return member;
    }
}
