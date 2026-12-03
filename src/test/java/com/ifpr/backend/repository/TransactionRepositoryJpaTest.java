package com.ifpr.backend.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.ifpr.backend.entity.Category;
import com.ifpr.backend.entity.Transaction;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.entity.Wallet;
import com.ifpr.backend.repository.TransactionRepository.MonthlyAmountProjection;

@DataJpaTest(
        properties = "spring.jpa.hibernate.ddl-auto=create-drop"
)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.ANY
)
class TransactionRepositoryJpaTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private TransactionRepository transactionRepository;

    private User owner;
    private Wallet mainWallet;
    private Wallet otherWallet;

    private Category incomeCategory;
    private Category expenseCategory;

    private static final LocalDate DECEMBER_START =
            LocalDate.of(2026, 12, 1);

    private static final LocalDate DECEMBER_END =
            LocalDate.of(2026, 12, 31);

    @BeforeEach
    void setUp() {

        owner = new User();
        owner.setName("Usuário Teste");
        owner.setEmail("repository-test@example.com");
        owner.setPasswordHash("test-password-hash");
        owner.setCreatedAt(
                LocalDateTime.of(2026, 1, 1, 10, 0)
        );

        entityManager.persist(owner);

        mainWallet = createWallet("Carteira Principal");
        otherWallet = createWallet("Outra Carteira");

        incomeCategory = createCategory(
                "Receitas",
                TransactionType.INCOME
        );

        expenseCategory = createCategory(
                "Despesas",
                TransactionType.EXPENSE
        );
    }

    @Test
    void shouldFilterByWalletTypeAndInclusiveDateRange() {

        Transaction first = createTransaction(
                mainWallet,
                TransactionType.EXPENSE,
                DECEMBER_START,
                "10.00"
        );

        Transaction last = createTransaction(
                mainWallet,
                TransactionType.EXPENSE,
                DECEMBER_END,
                "20.00"
        );

        createTransaction(
                mainWallet,
                TransactionType.EXPENSE,
                LocalDate.of(2026, 11, 30),
                "30.00"
        );

        createTransaction(
                mainWallet,
                TransactionType.INCOME,
                LocalDate.of(2026, 12, 15),
                "40.00"
        );

        createTransaction(
                otherWallet,
                TransactionType.EXPENSE,
                LocalDate.of(2026, 12, 15),
                "50.00"
        );

        flushAndClear();

        List<Transaction> result =
                transactionRepository
                        .findByWallet_IdAndTypeAndTransactionDateBetween(
                                mainWallet.getId(),
                                TransactionType.EXPENSE,
                                DECEMBER_START,
                                DECEMBER_END
                        );

        assertEquals(2, result.size());

        Set<Long> resultIds = result.stream()
                .map(Transaction::getId)
                .collect(Collectors.toSet());

        assertTrue(resultIds.contains(first.getId()));
        assertTrue(resultIds.contains(last.getId()));
    }

    @Test
    void shouldPaginateAndSortTransactions() {

        Transaction january = createTransaction(
                mainWallet,
                TransactionType.INCOME,
                LocalDate.of(2026, 1, 3),
                "100.00"
        );

        Transaction decemberThird = createTransaction(
                mainWallet,
                TransactionType.EXPENSE,
                LocalDate.of(2026, 12, 3),
                "120.00"
        );

        Transaction decemberTwentieth = createTransaction(
                mainWallet,
                TransactionType.INCOME,
                LocalDate.of(2026, 12, 20),
                "220.00"
        );

        createTransaction(
                otherWallet,
                TransactionType.INCOME,
                LocalDate.of(2026, 12, 25),
                "999.00"
        );

        flushAndClear();

        Sort sort = Sort.by(
                Sort.Order.desc("transactionDate"),
                Sort.Order.desc("id")
        );

        Pageable firstRequest = PageRequest.of(
                0,
                2,
                sort
        );

        Page<Transaction> firstPage =
                transactionRepository.findByWallet_Id(
                        mainWallet.getId(),
                        firstRequest
                );

        Page<Transaction> secondPage =
                transactionRepository.findByWallet_Id(
                        mainWallet.getId(),
                        firstRequest.next()
                );

        assertEquals(3L, firstPage.getTotalElements());
        assertEquals(2, firstPage.getTotalPages());
        assertEquals(2, firstPage.getContent().size());
        assertEquals(1, secondPage.getContent().size());

        assertEquals(
                decemberTwentieth.getId(),
                firstPage.getContent().get(0).getId()
        );

        assertEquals(
                decemberThird.getId(),
                firstPage.getContent().get(1).getId()
        );

        assertEquals(
                january.getId(),
                secondPage.getContent().get(0).getId()
        );

        assertTrue(secondPage.isLast());
    }

    @Test
    void shouldCalculateFinancialTotalsWithoutMixingWallets() {

        createTransaction(
                mainWallet,
                TransactionType.INCOME,
                DECEMBER_START,
                "150.00"
        );

        createTransaction(
                mainWallet,
                TransactionType.INCOME,
                DECEMBER_END,
                "20.00"
        );

        createTransaction(
                mainWallet,
                TransactionType.INCOME,
                LocalDate.of(2026, 1, 1),
                "25.00"
        );

        createTransaction(
                mainWallet,
                TransactionType.EXPENSE,
                LocalDate.of(2026, 12, 15),
                "15.00"
        );

        createTransaction(
                otherWallet,
                TransactionType.INCOME,
                LocalDate.of(2026, 12, 15),
                "999.00"
        );

        flushAndClear();

        BigDecimal allIncome =
                transactionRepository.sumAmountByWalletIdAndType(
                        mainWallet.getId(),
                        TransactionType.INCOME
                );

        BigDecimal decemberIncome =
                transactionRepository
                        .sumAmountByWalletIdAndTypeBetweenDates(
                                mainWallet.getId(),
                                TransactionType.INCOME,
                                DECEMBER_START,
                                DECEMBER_END
                        );

        BigDecimal decemberExpense =
                transactionRepository
                        .sumAmountByWalletIdAndTypeBetweenDates(
                                mainWallet.getId(),
                                TransactionType.EXPENSE,
                                DECEMBER_START,
                                DECEMBER_END
                        );

        assertAmount("195.00", allIncome);
        assertAmount("170.00", decemberIncome);
        assertAmount("15.00", decemberExpense);

        BigDecimal otherWalletExpense =
                transactionRepository.sumAmountByWalletIdAndType(
                        otherWallet.getId(),
                        TransactionType.EXPENSE
                );

        assertNull(otherWalletExpense);
    }

    @Test
    void shouldAggregateMonthlyTotalsByType() {

        createTransaction(
                mainWallet,
                TransactionType.INCOME,
                LocalDate.of(2026, 1, 5),
                "100.00"
        );

        createTransaction(
                mainWallet,
                TransactionType.EXPENSE,
                LocalDate.of(2026, 1, 15),
                "20.00"
        );

        createTransaction(
                mainWallet,
                TransactionType.INCOME,
                LocalDate.of(2026, 12, 1),
                "200.00"
        );

        createTransaction(
                mainWallet,
                TransactionType.EXPENSE,
                LocalDate.of(2026, 12, 31),
                "50.00"
        );

        createTransaction(
                mainWallet,
                TransactionType.INCOME,
                LocalDate.of(2027, 1, 1),
                "900.00"
        );

        createTransaction(
                otherWallet,
                TransactionType.INCOME,
                LocalDate.of(2026, 12, 20),
                "800.00"
        );

        flushAndClear();

        List<MonthlyAmountProjection> result =
                transactionRepository.findMonthlyTotals(
                        mainWallet.getId(),
                        LocalDate.of(2026, 1, 1),
                        LocalDate.of(2026, 12, 31)
                );

        assertEquals(4, result.size());

        assertAmount(
                "100.00",
                findMonthlyAmount(
                        result, 1, TransactionType.INCOME
                )
        );

        assertAmount(
                "20.00",
                findMonthlyAmount(
                        result, 1, TransactionType.EXPENSE
                )
        );

        assertAmount(
                "200.00",
                findMonthlyAmount(
                        result, 12, TransactionType.INCOME
                )
        );

        assertAmount(
                "50.00",
                findMonthlyAmount(
                        result, 12, TransactionType.EXPENSE
                )
        );
    }

    private Wallet createWallet(String name) {

        Wallet wallet = new Wallet();

        wallet.setName(name);
        wallet.setOwner(owner);
        wallet.setCreatedAt(
                LocalDateTime.of(2026, 1, 1, 10, 0)
        );

        entityManager.persist(wallet);

        return wallet;
    }

    private Category createCategory(
            String name,
            TransactionType type) {

        Category category = new Category();

        category.setName(name);
        category.setType(type);
        category.setUser(owner);

        entityManager.persist(category);

        return category;
    }

    private Transaction createTransaction(
            Wallet wallet,
            TransactionType type,
            LocalDate date,
            String amount) {

        Transaction transaction = new Transaction();

        transaction.setDescription("Transação de teste");
        transaction.setAmount(new BigDecimal(amount));
        transaction.setType(type);
        transaction.setTransactionDate(date);
        transaction.setWallet(wallet);

        if (type == TransactionType.INCOME) {
            transaction.setCategory(incomeCategory);
        } else {
            transaction.setCategory(expenseCategory);
        }

        transaction.setCreatedBy(owner);
        transaction.setCreatedAt(
                LocalDateTime.of(2026, 1, 1, 10, 0)
        );

        entityManager.persist(transaction);

        return transaction;
    }

    private void flushAndClear() {

        entityManager.flush();
        entityManager.clear();
    }

    private BigDecimal findMonthlyAmount(
            List<MonthlyAmountProjection> projections,
            int month,
            TransactionType type) {

        return projections.stream()
                .filter(item ->
                        item.getMonthNumber() == month
                                && item.getTransactionType() == type
                )
                .findFirst()
                .orElseThrow()
                .getTotalAmount();
    }

    private void assertAmount(
            String expected,
            BigDecimal actual) {

        assertNotNull(actual);

        assertEquals(
                0,
                new BigDecimal(expected).compareTo(actual)
        );
    }
}
