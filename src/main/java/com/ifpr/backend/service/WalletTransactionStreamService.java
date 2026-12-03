package com.ifpr.backend.service;

import java.io.IOException;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.ifpr.backend.entity.User;
import com.ifpr.backend.repository.WalletMemberRepository;

@Service
public class WalletTransactionStreamService {

    private static final long STREAM_TIMEOUT_MS = 300_000L;
    private static final long RECONNECT_DELAY_MS = 3_000L;

    private final WalletMemberRepository walletMemberRepository;

    private final ConcurrentMap<Long, Set<Subscription>> subscriptions = new ConcurrentHashMap<>();

    public WalletTransactionStreamService(WalletMemberRepository walletMemberRepository) {

        this.walletMemberRepository = walletMemberRepository;
    }

    public Optional<SseEmitter> subscribe(Long walletId, User requester) {

        boolean isMember =
                walletMemberRepository.existsByWallet_IdAndUser_Id(
                        walletId,
                        requester.getId()
                );

        if (!isMember) {
            return Optional.empty();
        }

        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);

        Subscription subscription = new Subscription(requester.getId(), emitter);

        emitter.onCompletion(
                () -> unregister(walletId, subscription)
        );

        emitter.onTimeout(() -> {
            unregister(walletId, subscription);
            emitter.complete();
        });

        emitter.onError(
                error -> unregister(walletId, subscription)
        );

        register(walletId, subscription);

        try {
            emitter.send(
                    SseEmitter.event()
                            .name("connected")
                            .reconnectTime(RECONNECT_DELAY_MS)
                            .data("ready")
            );
        } catch (IOException | IllegalStateException exception) {
            unregister(walletId, subscription);

            throw new IllegalStateException("Não foi possível estabelecer o canal de eventos", exception);
        }

        return Optional.of(emitter);
    }

    private void register(Long walletId, Subscription subscription) {

        subscriptions.compute(walletId, (id, current) -> {

            Set<Subscription> members = current;

            if (members == null) {
                members = ConcurrentHashMap.newKeySet();
            }

            members.add(subscription);

            return members;
        });
    }

    private void unregister(Long walletId, Subscription subscription) {

        subscriptions.computeIfPresent(
                walletId,
                (id, current) -> {

                    current.remove(subscription);

                    return current.isEmpty() ? null : current;
                }
        );
    }

    private record Subscription(
            Long userId,
            SseEmitter emitter
    ) {
    }
}
