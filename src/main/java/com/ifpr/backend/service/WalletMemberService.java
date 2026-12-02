package com.ifpr.backend.service;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ifpr.backend.dto.WalletMemberResponseDTO;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.repository.WalletMemberRepository;

@Service
public class WalletMemberService {

    private final WalletMemberRepository walletMemberRepository;

    public WalletMemberService(WalletMemberRepository walletMemberRepository) {

        this.walletMemberRepository = walletMemberRepository;
    }

    @Transactional(readOnly = true)
    public Optional<List<WalletMemberResponseDTO>> listMembers(Long walletId, User requester) {

        boolean isMember = walletMemberRepository
                .findByWallet_IdAndUser_Id(
                        walletId,
                        requester.getId()
                )
                .isPresent();

        if (!isMember) {
            return Optional.empty();
        }

        List<WalletMemberResponseDTO> response =
                walletMemberRepository.findByWallet_Id(walletId)
                        .stream()
                        .map(member -> new WalletMemberResponseDTO(
                                member.getId(),
                                member.getWallet().getId(),
                                member.getUser().getId(),
                                member.getUser().getName(),
                                member.getUser().getEmail(),
                                member.getRole(),
                                member.getJoinedAt()
                        ))
                        .toList();

        return Optional.of(response);
    }
}
