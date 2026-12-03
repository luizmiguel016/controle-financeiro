package com.ifpr.backend.service;

import java.io.IOException;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.ifpr.backend.event.TransactionChangedEvent;

import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.ifpr.backend.entity.User;
import com.ifpr.backend.repository.WalletMemberRepository;

@Service
public class WalletTransactionStreamService {

    private static final Logger logger = LoggerFactory.getLogger(WalletTransactionStreamService.class);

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

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleTransactionChange(TransactionChangedEvent event) {

        Set<Subscription> currentSubscriptions = subscriptions.get(event.walletId());

        if (currentSubscriptions == null) {
            return;
        }

        for (Subscription subscription : currentSubscriptions) {

            try {
                boolean stillMember =
                        walletMemberRepository
                                .existsByWallet_IdAndUser_Id(
                                        event.walletId(),
                                        subscription.userId()
                                );

                if (!stillMember) {
                    unregister(event.walletId(), subscription);
                    subscription.emitter().complete();
                    continue;
                }

                subscription.emitter().send(
                        SseEmitter.event()
                                .name("transaction-changed")
                                .data(event, MediaType.APPLICATION_JSON)
                );

            } catch (Exception exception) {

                unregister(event.walletId(), subscription);

                logger.warn("Falha ao enviar evento SSE da carteira {}", event.walletId(), exception);

                try {
                    subscription.emitter()
                            .completeWithError(exception);
                } catch (RuntimeException completionException) {
                    logger.warn("Falha ao encerrar conexão SSE", completionException);
                }
            }
        }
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
