package com.ifpr.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ifpr.backend.entity.WalletMember;

public interface WalletMemberRepository extends JpaRepository<WalletMember, Long> {

    List<WalletMember> findByWallet_Id(Long walletId);

    Optional<WalletMember> findByWallet_IdAndUser_Id(Long walletId, Long userId);

    boolean existsByWallet_IdAndUser_Id(Long walletId, Long userId);

    void deleteByWallet_Id(Long walletId);
}
