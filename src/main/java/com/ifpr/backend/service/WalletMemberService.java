package com.ifpr.backend.service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ifpr.backend.dto.WalletMemberCreationDTO;
import com.ifpr.backend.dto.WalletMemberResponseDTO;
import com.ifpr.backend.entity.User;
import com.ifpr.backend.entity.WalletMember;
import com.ifpr.backend.entity.WalletRole;
import com.ifpr.backend.exception.BusinessException;
import com.ifpr.backend.exception.ConflictException;
import com.ifpr.backend.exception.ResourceNotFoundException;
import com.ifpr.backend.repository.UserRepository;
import com.ifpr.backend.repository.WalletMemberRepository;

@Service
public class WalletMemberService {

    private final WalletMemberRepository walletMemberRepository;
    private final UserRepository userRepository;

    public WalletMemberService(WalletMemberRepository walletMemberRepository, UserRepository userRepository) {

        this.walletMemberRepository = walletMemberRepository;
        this.userRepository = userRepository;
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

    @Transactional
    public WalletMemberResponseDTO addMember(Long walletId, WalletMemberCreationDTO request, User requester) {

        WalletMember requesterMembership =
                walletMemberRepository
                        .findByWallet_IdAndUser_Id(
                                walletId,
                                requester.getId()
                        )
                        .orElseThrow(() ->
                                new ResourceNotFoundException("Carteira não encontrada"));

        boolean isOwner =
                requesterMembership.getRole() == WalletRole.OWNER
                && requester.getId().equals(
                        requesterMembership
                                .getWallet()
                                .getOwner()
                                .getId()
                );

        if (!isOwner) {
            throw new AccessDeniedException("Somente o proprietário pode adicionar membros");
        }

        if (request.role() == null || request.role() == WalletRole.OWNER) {

            throw new BusinessException("O papel do novo membro deve ser EDITOR ou VIEWER");
        }

        String email = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        User newMember = userRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Usuário não encontrado")
                );

        boolean alreadyMember =
                walletMemberRepository.existsByWallet_IdAndUser_Id(
                        walletId,
                        newMember.getId()
                );

        if (alreadyMember) {
            throw new ConflictException("Usuário já é membro desta carteira");
        }

        WalletMember membership = new WalletMember();

        membership.setWallet(requesterMembership.getWallet());
        membership.setUser(newMember);
        membership.setRole(request.role());

        WalletMember savedMember = walletMemberRepository.saveAndFlush(membership);

        return new WalletMemberResponseDTO(
                savedMember.getId(),
                savedMember.getWallet().getId(),
                savedMember.getUser().getId(),
                savedMember.getUser().getName(),
                savedMember.getUser().getEmail(),
                savedMember.getRole(),
                savedMember.getJoinedAt()
        );
    }
}
