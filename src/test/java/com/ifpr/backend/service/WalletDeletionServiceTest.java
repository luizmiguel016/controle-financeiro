package com.ifpr.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ifpr.backend.entity.User;
import com.ifpr.backend.entity.Wallet;
import com.ifpr.backend.exception.ConflictException;
import com.ifpr.backend.repository.WalletMemberRepository;
import com.ifpr.backend.repository.WalletRepository;

@ExtendWith(MockitoExtension.class)
class WalletDeletionServiceTest {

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
    void shouldDeleteOwnedWalletWithoutTransactions() {

        User owner = new User();
        owner.setId(3L);

        Wallet wallet = new Wallet();
        wallet.setId(10L);
        wallet.setOwner(owner);

        when(walletRepository.findByIdAndOwner_Id(10L, 3L))
                .thenReturn(Optional.of(wallet));

        boolean deleted = walletService.deleteOwned(10L, owner);

        assertTrue(deleted);

        verify(walletRepository).findByIdAndOwner_Id(10L, 3L);
        verify(walletRepository).hasTransactions(10L);

        verify(walletMemberRepository).deleteByWallet_Id(10L);
        verify(walletMemberRepository).flush();

        verify(walletRepository).delete(wallet);
    }

    @Test
    void shouldRejectDeletionOfWalletWithTransactions() {

        User owner = new User();
        owner.setId(3L);

        Wallet wallet = new Wallet();
        wallet.setId(10L);
        wallet.setOwner(owner);

        when(walletRepository.findByIdAndOwner_Id(10L, 3L))
                .thenReturn(Optional.of(wallet));

        when(walletRepository.hasTransactions(10L))
                .thenReturn(true);

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> walletService.deleteOwned(10L, owner)
        );

        assertEquals(
                "Não é possível excluir uma carteira que possui transações",
                exception.getMessage()
        );

        verify(walletRepository).findByIdAndOwner_Id(10L, 3L);
        verify(walletRepository).hasTransactions(10L);

        verify(walletMemberRepository, never())
                .deleteByWallet_Id(anyLong());

        verify(walletRepository, never())
                .delete(any(Wallet.class));
    }

    @Test
    void shouldNotDeleteAnotherUsersWallet() {

        User owner = new User();
        owner.setId(4L);

        when(walletRepository.findByIdAndOwner_Id(10L, 4L))
                .thenReturn(Optional.empty());

        boolean deleted = walletService.deleteOwned(10L, owner);

        assertFalse(deleted);

        verify(walletRepository).findByIdAndOwner_Id(10L, 4L);

        verify(walletRepository, never())
                .hasTransactions(anyLong());

        verify(walletRepository, never())
                .delete(any(Wallet.class));

        verifyNoInteractions(walletMemberRepository);
    }
}
