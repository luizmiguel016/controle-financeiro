package com.ifpr.backend.controller;

import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ifpr.backend.dto.PagedTransactionsResponseDTO;

import com.ifpr.backend.dto.TransactionCreationDTO;
import com.ifpr.backend.dto.TransactionResponseDTO;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.service.TransactionService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/wallets/{walletId}/transactions")
public class WalletTransactionController {

    private final TransactionService transactionService;

    public WalletTransactionController(TransactionService transactionService) {

        this.transactionService = transactionService;
    }

    @GetMapping
    public ResponseEntity<?> list(
            @PathVariable Long walletId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String direction,
            @AuthenticationPrincipal User requester) {

        boolean paginationRequested = page != null || size != null || sortBy != null || direction != null;

        if (paginationRequested) {

            Optional<PagedTransactionsResponseDTO> pagedResponse =
                    transactionService.listByWalletPage(
                            walletId,
                            type,
                            startDate,
                            endDate,
                            page,
                            size,
                            sortBy,
                            direction,
                            requester
                    );

            if (pagedResponse.isEmpty()) {
                return ResponseEntity.notFound().build();
            }

            return ResponseEntity.ok(pagedResponse.get());
        }

        Optional<List<TransactionResponseDTO>> response;

        if (startDate != null || endDate != null) {

            response = transactionService.listByWallet(
                    walletId,
                    type,
                    startDate,
                    endDate,
                    requester
            );

        } else if (type != null) {

            response = transactionService.listByWallet(walletId, type, requester);

        } else {

            response = transactionService.listByWallet(walletId, requester);
        }

        if (response.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(response.get());
    }

    @PostMapping
    public ResponseEntity<TransactionResponseDTO> create(
            @PathVariable Long walletId,
            @Valid @RequestBody TransactionCreationDTO request,
            @AuthenticationPrincipal User author) {

        Optional<TransactionResponseDTO> response =
                transactionService.createInWallet(
                        walletId,
                        request,
                        author
                );

        if (response.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response.get());
    }
}
