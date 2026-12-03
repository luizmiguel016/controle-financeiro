package com.ifpr.backend.controller;

import java.util.Optional;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ifpr.backend.dto.WalletCashFlowTrendResponseDTO;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.service.WalletCashFlowTrendService;

@RestController
@RequestMapping("/wallets/{walletId}/summary/trend")
public class WalletCashFlowTrendController {

    private final WalletCashFlowTrendService walletCashFlowTrendService;

    public WalletCashFlowTrendController(WalletCashFlowTrendService walletCashFlowTrendService) {

        this.walletCashFlowTrendService = walletCashFlowTrendService;
    }

    @GetMapping
    public ResponseEntity<WalletCashFlowTrendResponseDTO> getTrend(
            @PathVariable Long walletId,
            @RequestParam(required = false) String year,
            @AuthenticationPrincipal User requester) {

        Optional<WalletCashFlowTrendResponseDTO> response =
                walletCashFlowTrendService.getTrend(
                        walletId,
                        year,
                        requester
                );

        if (response.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(response.get());
    }
}
