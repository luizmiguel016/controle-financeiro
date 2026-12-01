
package com.ifpr.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.ifpr.backend.entity.Wallet;

public interface WalletRepository extends JpaRepository<Wallet, Long> {

    List<Wallet> findByOwner_Id(Long ownerId);

    Optional<Wallet> findByIdAndOwner_Id(Long id, Long ownerId);

    @Query("""
            SELECT CASE WHEN COUNT(t) > 0 THEN true ELSE false END
            FROM Transaction t
            WHERE t.wallet.id = :walletId
            """)
    boolean hasTransactions(@Param("walletId") Long walletId);
}
