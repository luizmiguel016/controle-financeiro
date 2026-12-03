package com.ifpr.backend.event;

public record TransactionChangedEvent(
        Long walletId,
        Long transactionId,
        Action action
) {

    public enum Action {
        CREATED,
        UPDATED,
        DELETED
    }
}
