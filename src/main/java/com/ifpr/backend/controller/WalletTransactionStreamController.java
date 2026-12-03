package com.ifpr.backend.controller;

import java.util.Optional;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.ifpr.backend.entity.User;
import com.ifpr.backend.service.WalletTransactionStreamService;


@RestController
@RequestMapping("/wallets/{walletId}/transactions")
public class WalletTransactionStreamController {

    private final WalletTransactionStreamService streamService;

    public WalletTransactionStreamController(WalletTransactionStreamService streamService) {

        this.streamService = streamService;
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream(@PathVariable Long walletId, @AuthenticationPrincipal User requester) {

        Optional<SseEmitter> response = streamService.subscribe(walletId, requester);

        if (response.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .body(response.get());
    }
}
