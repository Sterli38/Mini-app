package com.minibank.kafka;

import java.math.BigDecimal;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

public final class TransactionEvent {
    public final UUID eventId;
    public final Long fromAccountId;
    public final Long toAccountId;
    public final BigDecimal amount;

    @JsonCreator
    public TransactionEvent(@JsonProperty("eventId") UUID eventId,
                            @JsonProperty("fromAccountId") Long fromAccountId,
                            @JsonProperty("toAccountId") Long toAccountId,
                            @JsonProperty("amount") BigDecimal amount) {
        if (eventId == null || fromAccountId == null || toAccountId == null
                || fromAccountId.equals(toAccountId) || amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Invalid transfer event");
        }
        this.eventId = eventId;
        this.fromAccountId = fromAccountId;
        this.toAccountId = toAccountId;
        this.amount = amount;
    }

    public static TransactionEvent create(Long from, Long to, BigDecimal amount) {
        return new TransactionEvent(UUID.randomUUID(), from, to, amount);
    }
}
