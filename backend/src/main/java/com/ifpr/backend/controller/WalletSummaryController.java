package com.ifpr.backend.controller;

import java.util.Optional;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ifpr.backend.dto.WalletSummaryResponseDTO;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.service.WalletSummaryService;

@RestController
@RequestMapping("/wallets/{walletId}/summary")
public class WalletSummaryController {

    private final WalletSummaryService walletSummaryService;

    public WalletSummaryController(WalletSummaryService walletSummaryService) {

        this.walletSummaryService = walletSummaryService;
    }

    @GetMapping
    public ResponseEntity<WalletSummaryResponseDTO> getSummary(@PathVariable Long walletId, @AuthenticationPrincipal User requester) {

        Optional<WalletSummaryResponseDTO> response =
                walletSummaryService.getSummary(
                        walletId,
                        requester
                );

        if (response.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(response.get());
    }
}
