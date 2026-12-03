package com.ifpr.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.ifpr.backend.entity.WalletMember;

public interface WalletMemberRepository
        extends JpaRepository<WalletMember, Long> {

    List<WalletMember> findByWallet_Id(Long walletId);

    Optional<WalletMember> findByWallet_IdAndUser_Id(Long walletId, Long userId);

    boolean existsByWallet_IdAndUser_Id(Long walletId, Long userId);

    void deleteByWallet_Id(Long walletId);

    @Query("""
            SELECT member
            FROM WalletMember member
            JOIN FETCH member.wallet wallet
            JOIN FETCH wallet.owner
            WHERE member.user.id = :userId
            ORDER BY wallet.id
            """)
    List<WalletMember> findAccessibleByUserId(
            @Param("userId") Long userId
    );
}
