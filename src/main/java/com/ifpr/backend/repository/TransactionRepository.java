package com.ifpr.backend.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.ifpr.backend.entity.Transaction;
import com.ifpr.backend.entity.TransactionType;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    List<Transaction> findByWallet_Id(Long walletId);

    Optional<Transaction> findByIdAndWallet_Owner_Id(Long id, Long ownerId);

    @Query("""
            SELECT SUM(t.amount)
            FROM Transaction t
            WHERE t.wallet.id = :walletId
              AND t.type = :type
            """)
    BigDecimal sumAmountByWalletIdAndType(@Param("walletId") Long walletId, @Param("type") TransactionType type);
}
