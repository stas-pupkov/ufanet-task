package ru.ufanet.task.cache.domain;

import ru.ufanet.task.common.domain.SubscriptionType;
import ru.ufanet.task.common.event.InvoiceIssuedEvent;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Снимок выставленного счёта, записываемый по событию {@code invoice.issued}.
 */
public record InvoiceSnapshot(
        UUID invoiceId,
        Long userId,
        LocalDate issuedAt,
        BigDecimal amount,
        SubscriptionType subscriptionType,
        LocalDate subscriptionActivationDate
) {

    public static InvoiceSnapshot from(InvoiceIssuedEvent event) {
        return new InvoiceSnapshot(
                event.invoiceId(),
                event.userId(),
                event.issuedAt(),
                event.amount(),
                event.subscriptionType(),
                event.subscriptionActivationDate()
        );
    }
}
