package com.ifpr.backend.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.ApplicationEventPublisherAware;

import com.ifpr.backend.event.TransactionChangedEvent;
import com.ifpr.backend.event.TransactionChangedEvent.Action;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.ifpr.backend.dto.PagedTransactionsResponseDTO;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ifpr.backend.dto.TransactionCreationDTO;
import com.ifpr.backend.dto.TransactionResponseDTO;
import com.ifpr.backend.dto.TransactionUpdateDTO;
import com.ifpr.backend.entity.Category;
import com.ifpr.backend.entity.Transaction;
import com.ifpr.backend.entity.TransactionType;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.entity.Wallet;
import com.ifpr.backend.entity.WalletMember;
import com.ifpr.backend.entity.WalletRole;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.repository.CategoryRepository;
import com.ifpr.backend.repository.TransactionRepository;
import com.ifpr.backend.repository.WalletMemberRepository;

@Service
public class TransactionService implements ApplicationEventPublisherAware {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id",
            "transactionDate",
            "amount",
            "description",
            "createdAt"
    );

    private final TransactionRepository transactionRepository;
    private final CategoryRepository categoryRepository;
    private final WalletMemberRepository walletMemberRepository;

    private ApplicationEventPublisher eventPublisher;

    @Override
    public void setApplicationEventPublisher(ApplicationEventPublisher eventPublisher) {

        this.eventPublisher = eventPublisher;
    }

    public TransactionService(
            TransactionRepository transactionRepository,
            CategoryRepository categoryRepository,
            WalletMemberRepository walletMemberRepository) {

        this.transactionRepository = transactionRepository;
        this.categoryRepository = categoryRepository;
        this.walletMemberRepository = walletMemberRepository;
    }

    @Transactional
    public Optional<TransactionResponseDTO> createInWallet(Long walletId, TransactionCreationDTO dto, User author) {

        if (!walletId.equals(dto.walletId())) {
            throw new BusinessException("A carteira da URL deve corresponder à carteira informada na transação");
        }

        return create(dto, author);
    }

    @Transactional
    public Optional<TransactionResponseDTO> create(TransactionCreationDTO dto, User author) {

        Optional<WalletMember> membership =
                walletMemberRepository.findByWallet_IdAndUser_Id(
                        dto.walletId(),
                        author.getId()
                );

        if (membership.isEmpty()) {
            return Optional.empty();
        }

        requireWritePermission(membership.get(), author);

        Optional<Category> category =
                categoryRepository.findByIdAndUser_Id(
                        dto.categoryId(),
                        author.getId()
                );

        if (category.isEmpty()) {
            return Optional.empty();
        }

        validateCategoryType(category.get(), dto.type());

        Transaction transaction = new Transaction();

        transaction.setDescription(dto.description().trim());
        transaction.setAmount(dto.amount());
        transaction.setType(dto.type());
        transaction.setTransactionDate(dto.transactionDate());
        transaction.setWallet(membership.get().getWallet());
        transaction.setCategory(category.get());
        transaction.setCreatedBy(author);
        transaction.setCreatedAt(LocalDateTime.now());

        Transaction savedTransaction = 
                transactionRepository.save(transaction);

        publishChange(savedTransaction.getWallet().getId(), savedTransaction.getId(), Action.CREATED);


        return Optional.of(toResponse(savedTransaction));
    }

    @Transactional(readOnly = true)
    public Optional<List<TransactionResponseDTO>> listByWallet(Long walletId, User requester) {

        return listByWallet(walletId, null, null, null, requester);
    }

    @Transactional(readOnly = true)
    public Optional<List<TransactionResponseDTO>> listByWallet(Long walletId, String type, User requester) {

        return listByWallet(walletId, type, null, null, requester);
    }

    @Transactional(readOnly = true)
    public Optional<List<TransactionResponseDTO>> listByWallet(
            Long walletId,
            String type,
            String startDate,
            String endDate,
            User requester) {

        Optional<WalletMember> membership =
                walletMemberRepository.findByWallet_IdAndUser_Id(
                        walletId,
                        requester.getId()
                );

        if (membership.isEmpty()) {
            return Optional.empty();
        }

        TransactionType transactionType = null;

        if (type != null) {
            try {
                transactionType = TransactionType.valueOf(type);
            } catch (IllegalArgumentException exception) {
                throw new BusinessException("Tipo de transação inválido: utilize INCOME ou EXPENSE");
            }
        }

        if ((startDate == null) != (endDate == null)) {
            throw new BusinessException("Informe startDate e endDate juntos");
        }

        LocalDate parsedStartDate = null;
        LocalDate parsedEndDate = null;

        if (startDate != null) {
            try {
                parsedStartDate = LocalDate.parse(startDate);
                parsedEndDate = LocalDate.parse(endDate);
            } catch (DateTimeParseException exception) {
                throw new BusinessException("As datas devem estar no formato yyyy-MM-dd");
            }

            if (parsedStartDate.isAfter(parsedEndDate)) {
                throw new BusinessException("A data inicial não pode ser posterior à data final");
            }
        }

        List<Transaction> transactions;

        if (parsedStartDate == null) {

            if (transactionType == null) {
                transactions = transactionRepository.findByWallet_Id(walletId);
            } else {
                transactions = transactionRepository.findByWallet_IdAndType(walletId,transactionType);
            }

        } else {

            if (transactionType == null) {
                transactions =
                        transactionRepository
                                .findByWallet_IdAndTransactionDateBetween(
                                        walletId,
                                        parsedStartDate,
                                        parsedEndDate
                                );
            } else {
                transactions =
                        transactionRepository
                                .findByWallet_IdAndTypeAndTransactionDateBetween(
                                        walletId,
                                        transactionType,
                                        parsedStartDate,
                                        parsedEndDate
                                );
            }
        }

        List<TransactionResponseDTO> response =
                transactions.stream()
                        .map(this::toResponse)
                        .toList();

        return Optional.of(response);
    }

    @Transactional(readOnly = true)
    public Optional<PagedTransactionsResponseDTO> listByWalletPage(
            Long walletId,
            String type,
            String startDate,
            String endDate,
            String page,
            String size,
            String sortBy,
            String direction,
            User requester) {

        boolean isMember =
                walletMemberRepository.existsByWallet_IdAndUser_Id(
                        walletId,
                        requester.getId()
                );

        if (!isMember) {
            return Optional.empty();
        }

        int pageNumber = parsePage(page);
        int pageSize = parseSize(size);

        String sortField = sortBy == null ? "transactionDate" : sortBy;

        if (!ALLOWED_SORT_FIELDS.contains(sortField)) {
            throw new BusinessException("Campo de ordenação inválido");
        }

        Sort.Direction sortDirection = parseDirection(direction);

        Sort sort = Sort.by(sortDirection, sortField);

        if (!sortField.equals("id")) {
            sort = sort.and(Sort.by(Sort.Direction.DESC, "id"));
        }

        Pageable pageable = PageRequest.of(pageNumber, pageSize, sort);

        TransactionType transactionType = null;

        if (type != null) {
            try {
                transactionType = TransactionType.valueOf(type);
            } catch (IllegalArgumentException exception) {
                throw new BusinessException("Tipo de transação inválido: utilize INCOME ou EXPENSE");
            }
        }

        if ((startDate == null) != (endDate == null)) {
            throw new BusinessException("Informe startDate e endDate juntos");
        }

        LocalDate parsedStartDate = null;
        LocalDate parsedEndDate = null;

        if (startDate != null) {
            try {
                parsedStartDate = LocalDate.parse(startDate);
                parsedEndDate = LocalDate.parse(endDate);
            } catch (DateTimeParseException exception) {
                throw new BusinessException("As datas devem estar no formato yyyy-MM-dd");
            }

            if (parsedStartDate.isAfter(parsedEndDate)) {
                throw new BusinessException("A data inicial não pode ser posterior à data final");
            }
        }

        Page<Transaction> transactions;

        if (parsedStartDate == null) {

            if (transactionType == null) {
                transactions =
                        transactionRepository.findByWallet_Id(
                                walletId,
                                pageable
                        );
            } else {
                transactions =
                        transactionRepository.findByWallet_IdAndType(
                                walletId,
                                transactionType,
                                pageable
                        );
            }

        } else {

            if (transactionType == null) {
                transactions =
                        transactionRepository
                                .findByWallet_IdAndTransactionDateBetween(
                                        walletId,
                                        parsedStartDate,
                                        parsedEndDate,
                                        pageable
                                );
            } else {
                transactions =
                        transactionRepository
                                .findByWallet_IdAndTypeAndTransactionDateBetween(
                                        walletId,
                                        transactionType,
                                        parsedStartDate,
                                        parsedEndDate,
                                        pageable
                                );
            }
        }

        Page<TransactionResponseDTO> result = transactions.map(this::toResponse);

        PagedTransactionsResponseDTO response =
                new PagedTransactionsResponseDTO(
                        result.getContent(),
                        result.getNumber(),
                        result.getSize(),
                        result.getTotalElements(),
                        result.getTotalPages(),
                        result.isLast()
                );

        return Optional.of(response);
    }

    private int parsePage(String page) {

        if (page == null) {
            return 0;
        }

        try {
            int value = Integer.parseInt(page);

            if (value < 0) {
                throw new BusinessException("A página deve ser maior ou igual a zero");
            }

            return value;

        } catch (NumberFormatException exception) {
            throw new BusinessException("A página deve ser um número inteiro válido");
        }
    }

    private int parseSize(String size) {

        if (size == null) {
            return 20;
        }

        try {
            int value = Integer.parseInt(size);

            if (value < 1 || value > 100) {
                throw new BusinessException("O tamanho da página deve estar entre 1 e 100");
            }

            return value;

        } catch (NumberFormatException exception) {
            throw new BusinessException("O tamanho da página deve ser um número inteiro válido");
        }
    }

    private Sort.Direction parseDirection(String direction) {

        if (direction == null) {
            return Sort.Direction.DESC;
        }

        if (!direction.equals("ASC") && !direction.equals("DESC")) {
            throw new BusinessException("A direção deve ser ASC ou DESC");
        }

        return Sort.Direction.valueOf(direction);
    }

    @Transactional(readOnly = true)
    public Optional<TransactionResponseDTO> findById(Long id, User requester) {

        Optional<Transaction> existingTransaction = transactionRepository.findById(id);

        if (existingTransaction.isEmpty()) {
            return Optional.empty();
        }

        Transaction transaction = existingTransaction.get();

        boolean isMember =
                walletMemberRepository.existsByWallet_IdAndUser_Id(
                        transaction.getWallet().getId(),
                        requester.getId()
                );

        if (!isMember) {
            return Optional.empty();
        }

        return Optional.of(toResponse(transaction));
    }

    @Transactional
    public Optional<TransactionResponseDTO> update(Long id, TransactionUpdateDTO dto, User requester) {

        Optional<Transaction> existingTransaction = transactionRepository.findById(id);

        if (existingTransaction.isEmpty()) {
            return Optional.empty();
        }

        Transaction transaction = existingTransaction.get();
        Long sourceWalletId = transaction.getWallet().getId();

        Optional<WalletMember> sourceMembership =
                walletMemberRepository.findByWallet_IdAndUser_Id(
                        sourceWalletId,
                        requester.getId()
                );

        if (sourceMembership.isEmpty()) {
            return Optional.empty();
        }

        requireWritePermission(sourceMembership.get(), requester);

        Wallet destinationWallet;

        if (sourceWalletId.equals(dto.walletId())) {

            destinationWallet = transaction.getWallet();

        } else {

            Optional<WalletMember> destinationMembership =
                    walletMemberRepository.findByWallet_IdAndUser_Id(
                            dto.walletId(),
                            requester.getId()
                    );

            if (destinationMembership.isEmpty()) {
                return Optional.empty();
            }

            requireWritePermission(destinationMembership.get(), requester);

            destinationWallet = destinationMembership.get().getWallet();
        }

        Optional<Category> category =
                categoryRepository.findByIdAndUser_Id(
                        dto.categoryId(),
                        requester.getId()
                );

        if (category.isEmpty()) {
            return Optional.empty();
        }

        validateCategoryType(category.get(), dto.type());

        transaction.setDescription(dto.description().trim());
        transaction.setAmount(dto.amount());
        transaction.setType(dto.type());
        transaction.setTransactionDate(dto.transactionDate());
        transaction.setWallet(destinationWallet);
        transaction.setCategory(category.get());

        Transaction savedTransaction =
                transactionRepository.save(transaction);

        Long destinationWalletId = savedTransaction.getWallet().getId();

        publishChange(sourceWalletId, savedTransaction.getId(), Action.UPDATED);

        if (!sourceWalletId.equals(destinationWalletId)) {

            publishChange(destinationWalletId, savedTransaction.getId(), Action.UPDATED);
        }

        return Optional.of(toResponse(savedTransaction));
    }

    @Transactional
    public boolean delete(Long id, User requester) {

        Optional<Transaction> existingTransaction = transactionRepository.findById(id);

        if (existingTransaction.isEmpty()) {
            return false;
        }

        Transaction transaction = existingTransaction.get();

        Optional<WalletMember> membership =
                walletMemberRepository.findByWallet_IdAndUser_Id(
                        transaction.getWallet().getId(),
                        requester.getId()
                );

        if (membership.isEmpty()) {
            return false;
        }

        requireWritePermission(membership.get(), requester);

        Long walletId = transaction.getWallet().getId();
        Long transactionId = transaction.getId();

        transactionRepository.delete(transaction);

        publishChange(walletId, transactionId, Action.DELETED);

        return true;
    }

    private void publishChange(Long walletId, Long transactionId, Action action) {

        if (eventPublisher == null) {
            return;
        }

        eventPublisher.publishEvent(
                new TransactionChangedEvent(
                        walletId,
                        transactionId,
                        action
                )
        );
    }

    private void requireWritePermission(WalletMember membership, User requester) {

        WalletRole role = membership.getRole();

        boolean isActualOwner =
                role == WalletRole.OWNER
                && requester.getId().equals(
                        membership.getWallet()
                                .getOwner()
                                .getId()
                );

        boolean isEditor = role == WalletRole.EDITOR;

        if (!isActualOwner && !isEditor) {
            throw new AccessDeniedException("Somente proprietário ou editor podem modificar transações");
        }
    }

    private void validateCategoryType(Category category, TransactionType transactionType) {

        if (category.getType() != transactionType) {
            throw new BusinessException("O tipo da transação deve corresponder ao tipo da categoria");
        }
    }

    private TransactionResponseDTO toResponse(Transaction transaction) {

        return new TransactionResponseDTO(
                transaction.getId(),
                transaction.getDescription(),
                transaction.getAmount(),
                transaction.getType(),
                transaction.getTransactionDate(),
                transaction.getWallet().getId(),
                transaction.getCategory().getId(),
                transaction.getCreatedBy().getId(),
                transaction.getCreatedAt()
        );
    }
}
