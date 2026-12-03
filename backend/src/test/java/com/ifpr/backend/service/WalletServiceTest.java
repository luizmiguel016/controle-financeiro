package com.ifpr.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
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
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ifpr.backend.dto.WalletCreationDTO;
import com.ifpr.backend.dto.WalletResponseDTO;
import com.ifpr.backend.dto.WalletUpdateDTO;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.entity.Wallet;
import com.ifpr.backend.entity.WalletMember;
import com.ifpr.backend.entity.WalletRole;
import com.ifpr.backend.repository.WalletMemberRepository;
import com.ifpr.backend.repository.WalletRepository;

@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private WalletMemberRepository walletMemberRepository;

    private WalletService walletService;

    @BeforeEach
    void setUp() {
        walletService = new WalletService(
                walletRepository,
                walletMemberRepository
        );
    }

    @Test
    void shouldCreateWalletForAuthenticatedUser() {

        User owner = new User();
        owner.setId(3L);

        WalletCreationDTO dto =
                new WalletCreationDTO("  Despesas da Casa  ");

        when(walletRepository.save(any(Wallet.class)))
                .thenAnswer(invocation -> {
                    Wallet wallet = invocation.getArgument(0);
                    wallet.setId(1L);
                    return wallet;
                });

        WalletResponseDTO response =
                walletService.create(dto, owner);

        assertEquals(1L, response.id());
        assertEquals("Despesas da Casa", response.name());
        assertEquals(3L, response.ownerId());
        assertNotNull(response.createdAt());

        ArgumentCaptor<Wallet> walletCaptor =
                ArgumentCaptor.forClass(Wallet.class);

        ArgumentCaptor<WalletMember> memberCaptor =
                ArgumentCaptor.forClass(WalletMember.class);

        verify(walletRepository).save(walletCaptor.capture());
        verify(walletMemberRepository).save(memberCaptor.capture());

        Wallet savedWallet = walletCaptor.getValue();
        WalletMember savedMember = memberCaptor.getValue();

        assertSame(owner, savedWallet.getOwner());
        assertSame(savedWallet, savedMember.getWallet());
        assertSame(owner, savedMember.getUser());
        assertEquals(WalletRole.OWNER, savedMember.getRole());

        InOrder order = inOrder(
                walletRepository,
                walletMemberRepository
        );

        order.verify(walletRepository).save(any(Wallet.class));
        order.verify(walletMemberRepository).save(any(WalletMember.class));
    }

    @Test
    void shouldPropagateFailureWhenOwnerMembershipCannotBeSaved() {

        User owner = new User();
        owner.setId(3L);

        WalletCreationDTO dto =
                new WalletCreationDTO("Carteira QA");

        when(walletRepository.save(any(Wallet.class)))
                .thenAnswer(invocation -> {
                    Wallet wallet = invocation.getArgument(0);
                    wallet.setId(1L);
                    return wallet;
                });

        when(walletMemberRepository.save(any(WalletMember.class)))
                .thenThrow(new IllegalStateException(
                        "Falha simulada ao salvar participação"
                ));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> walletService.create(dto, owner)
        );

        assertEquals(
                "Falha simulada ao salvar participação",
                exception.getMessage()
        );

        verify(walletRepository).save(any(Wallet.class));
        verify(walletMemberRepository).save(any(WalletMember.class));
    }

    @Test
    void shouldListOnlyOwnedWallets() {

        User owner = new User();
        owner.setId(3L);

        Wallet wallet = new Wallet();
        wallet.setId(1L);
        wallet.setName("Despesas da Casa");
        wallet.setOwner(owner);
        wallet.setCreatedAt(LocalDateTime.now());

        when(walletRepository.findByOwner_Id(3L))
                .thenReturn(List.of(wallet));

        List<WalletResponseDTO> response =
                walletService.listOwned(owner);

        assertEquals(1, response.size());
        assertEquals(1L, response.get(0).id());
        assertEquals("Despesas da Casa", response.get(0).name());
        assertEquals(3L, response.get(0).ownerId());

        verify(walletRepository).findByOwner_Id(3L);
        verifyNoInteractions(walletMemberRepository);
    }

    @Test
    void shouldReturnEmptyListWhenUserHasNoWallets() {

        User owner = new User();
        owner.setId(4L);

        when(walletRepository.findByOwner_Id(4L))
                .thenReturn(List.of());

        List<WalletResponseDTO> response =
                walletService.listOwned(owner);

        assertTrue(response.isEmpty());

        verify(walletRepository).findByOwner_Id(4L);
        verifyNoInteractions(walletMemberRepository);
    }

    @Test
    void shouldFindWalletByIdAndOwner() {

        User owner = new User();
        owner.setId(3L);

        Wallet wallet = new Wallet();
        wallet.setId(1L);
        wallet.setName("Despesas da Casa");
        wallet.setOwner(owner);
        wallet.setCreatedAt(LocalDateTime.now());

        when(walletRepository.findByIdAndOwner_Id(1L, 3L))
                .thenReturn(Optional.of(wallet));

        Optional<WalletResponseDTO> response =
                walletService.findOwnedById(1L, owner);

        assertTrue(response.isPresent());
        assertEquals(1L, response.get().id());
        assertEquals(3L, response.get().ownerId());

        verify(walletRepository).findByIdAndOwner_Id(1L, 3L);
        verifyNoInteractions(walletMemberRepository);
    }

    @Test
    void shouldNotFindWalletOwnedByAnotherUser() {

        User owner = new User();
        owner.setId(4L);

        when(walletRepository.findByIdAndOwner_Id(1L, 4L))
                .thenReturn(Optional.empty());

        Optional<WalletResponseDTO> response =
                walletService.findOwnedById(1L, owner);

        assertTrue(response.isEmpty());

        verify(walletRepository).findByIdAndOwner_Id(1L, 4L);
        verifyNoInteractions(walletMemberRepository);
    }

    @Test
    void shouldUpdateWalletOwnedByUser() {

        User owner = new User();
        owner.setId(3L);

        Wallet wallet = new Wallet();
        wallet.setId(1L);
        wallet.setName("Despesas da Casa");
        wallet.setOwner(owner);
        wallet.setCreatedAt(LocalDateTime.now());

        WalletUpdateDTO dto =
                new WalletUpdateDTO("  Despesas Familiares  ");

        when(walletRepository.findByIdAndOwner_Id(1L, 3L))
                .thenReturn(Optional.of(wallet));

        when(walletRepository.save(wallet))
                .thenReturn(wallet);

        Optional<WalletResponseDTO> response =
                walletService.updateOwned(1L, dto, owner);

        assertTrue(response.isPresent());
        assertEquals("Despesas Familiares", response.get().name());
        assertEquals(3L, response.get().ownerId());
        assertEquals("Despesas Familiares", wallet.getName());

        verify(walletRepository).findByIdAndOwner_Id(1L, 3L);
        verify(walletRepository).save(wallet);
        verifyNoInteractions(walletMemberRepository);
    }

    @Test
    void shouldNotUpdateWalletOwnedByAnotherUser() {

        User owner = new User();
        owner.setId(4L);

        WalletUpdateDTO dto =
                new WalletUpdateDTO("Nome Alterado");

        when(walletRepository.findByIdAndOwner_Id(1L, 4L))
                .thenReturn(Optional.empty());

        Optional<WalletResponseDTO> response =
                walletService.updateOwned(1L, dto, owner);

        assertTrue(response.isEmpty());

        verify(walletRepository).findByIdAndOwner_Id(1L, 4L);
        verify(walletRepository, never()).save(any(Wallet.class));
        verifyNoInteractions(walletMemberRepository);
    }

    @Test
    void shouldDeleteWalletOwnedByUser() {

        User owner = new User();
        owner.setId(3L);

        Wallet wallet = new Wallet();
        wallet.setId(1L);
        wallet.setOwner(owner);

        when(walletRepository.findByIdAndOwner_Id(1L, 3L))
                .thenReturn(Optional.of(wallet));

        boolean deleted = walletService.deleteOwned(1L, owner);

        assertTrue(deleted);

        InOrder order = inOrder(
                walletRepository,
                walletMemberRepository
        );

        order.verify(walletRepository).findByIdAndOwner_Id(1L, 3L);
        order.verify(walletRepository).hasTransactions(1L);
        order.verify(walletMemberRepository).deleteByWallet_Id(1L);
        order.verify(walletMemberRepository).flush();
        order.verify(walletRepository).delete(wallet);
    }

    @Test
    void shouldNotDeleteWalletOwnedByAnotherUser() {

        User owner = new User();
        owner.setId(4L);

        when(walletRepository.findByIdAndOwner_Id(1L, 4L))
                .thenReturn(Optional.empty());

        boolean deleted = walletService.deleteOwned(1L, owner);

        assertFalse(deleted);

        verify(walletRepository).findByIdAndOwner_Id(1L, 4L);
        verify(walletRepository, never()).delete(any(Wallet.class));
        verifyNoInteractions(walletMemberRepository);
    }
}
