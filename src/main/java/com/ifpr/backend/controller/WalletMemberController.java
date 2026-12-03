package com.ifpr.backend.controller;

import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ifpr.backend.dto.WalletMemberCreationDTO;
import com.ifpr.backend.dto.WalletMemberResponseDTO;
import com.ifpr.backend.dto.WalletMemberRoleUpdateDTO;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.service.WalletMemberService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/wallets/{walletId}/members")
public class WalletMemberController {

    private final WalletMemberService walletMemberService;

    public WalletMemberController(WalletMemberService walletMemberService) {

        this.walletMemberService = walletMemberService;
    }

    @GetMapping
    public ResponseEntity<List<WalletMemberResponseDTO>> listMembers(@PathVariable Long walletId, @AuthenticationPrincipal User requester) {

        Optional<List<WalletMemberResponseDTO>> response =
                walletMemberService.listMembers(
                        walletId,
                        requester
                );

        if (response.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(response.get());
    }

    @PostMapping
    public ResponseEntity<WalletMemberResponseDTO> addMember(
            @PathVariable Long walletId,
            @Valid @RequestBody WalletMemberCreationDTO request,
            @AuthenticationPrincipal User requester) {

        WalletMemberResponseDTO response =
                walletMemberService.addMember(
                        walletId,
                        request,
                        requester
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @PatchMapping("/{userId}")
    public ResponseEntity<WalletMemberResponseDTO> updateMemberRole(
            @PathVariable Long walletId,
            @PathVariable Long userId,
            @Valid @RequestBody WalletMemberRoleUpdateDTO request,
            @AuthenticationPrincipal User requester) {

        WalletMemberResponseDTO response =
                walletMemberService.updateMemberRole(
                        walletId,
                        userId,
                        request,
                        requester
                );

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> removeMember(@PathVariable Long walletId, @PathVariable Long userId, @AuthenticationPrincipal User requester) {

        walletMemberService.removeMember(
                walletId,
                userId,
                requester
        );

        return ResponseEntity.noContent().build();
    }
}
