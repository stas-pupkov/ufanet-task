package ru.ufanet.task.cache.api;

import ru.ufanet.task.cache.domain.InvoiceSnapshot;
import ru.ufanet.task.common.domain.SubscriptionType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record InvoiceResponse(
        UUID invoiceId,
        Long userId,
        LocalDate issuedAt,
        BigDecimal amount,
        SubscriptionType subscriptionType,
        LocalDate subscriptionActivationDate
) {

    public static InvoiceResponse from(InvoiceSnapshot snapshot) {
        return new InvoiceResponse(
                snapshot.invoiceId(),
                snapshot.userId(),
                snapshot.issuedAt(),
                snapshot.amount(),
                snapshot.subscriptionType(),
                snapshot.subscriptionActivationDate()
        );
    }
}
