package com.ifpr.backend.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.ifpr.backend.entity.Transaction;
import com.ifpr.backend.entity.TransactionType;

public interface TransactionRepository
        extends JpaRepository<Transaction, Long> {

    List<Transaction> findByWallet_Id(Long walletId);

    List<Transaction> findByWallet_IdAndType(Long walletId, TransactionType type);

    List<Transaction> findByWallet_IdAndTransactionDateBetween(Long walletId, LocalDate startDate, LocalDate endDate);

    List<Transaction> findByWallet_IdAndTypeAndTransactionDateBetween(Long walletId, TransactionType type, LocalDate startDate, 
            LocalDate endDate
    );

    Page<Transaction> findByWallet_Id(Long walletId, Pageable pageable);

    Page<Transaction> findByWallet_IdAndType(Long walletId, TransactionType type, Pageable pageable);

    Page<Transaction> findByWallet_IdAndTransactionDateBetween(
            Long walletId,
            LocalDate startDate,
            LocalDate endDate,
            Pageable pageable
    );

    Page<Transaction> findByWallet_IdAndTypeAndTransactionDateBetween(
            Long walletId,
            TransactionType type,
            LocalDate startDate,
            LocalDate endDate,
            Pageable pageable
    );


    Optional<Transaction> findByIdAndWallet_Owner_Id(Long id, Long ownerId);

    @Query("""
            SELECT SUM(t.amount)
            FROM Transaction t
            WHERE t.wallet.id = :walletId
              AND t.type = :type
            """)
    BigDecimal sumAmountByWalletIdAndType(
            @Param("walletId") Long walletId,
            @Param("type") TransactionType type
    );

    @Query("""
            SELECT SUM(t.amount)
            FROM Transaction t
            WHERE t.wallet.id = :walletId
              AND t.type = :type
              AND t.transactionDate BETWEEN :startDate AND :endDate
            """)
    BigDecimal sumAmountByWalletIdAndTypeBetweenDates(
            @Param("walletId") Long walletId,
            @Param("type") TransactionType type,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("""
            SELECT MONTH(t.transactionDate) AS monthNumber,
                   t.type AS transactionType,
                   SUM(t.amount) AS totalAmount
            FROM Transaction t
            WHERE t.wallet.id = :walletId
              AND t.transactionDate BETWEEN :startDate AND :endDate
            GROUP BY MONTH(t.transactionDate), t.type
            """)
    List<MonthlyAmountProjection> findMonthlyTotals(
            @Param("walletId") Long walletId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    interface MonthlyAmountProjection {

        Integer getMonthNumber();

        TransactionType getTransactionType();

        BigDecimal getTotalAmount();
    }
}
