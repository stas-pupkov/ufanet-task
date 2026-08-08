package ru.ufanet.task.common.event;

import ru.ufanet.task.common.domain.SubscriptionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * По подписке выставлен очередной счёт.
 *
 * @param eventId                    идентификатор события
 * @param occurredAt                 момент возникновения события
 * @param invoiceId                  идентификатор счёта
 * @param userId                     идентификатор пользователя
 * @param subscriptionId             идентификатор подписки
 * @param subscriptionType           тип подписки
 * @param amount                     стоимость подписки на момент выставления счёта
 * @param issuedAt                   дата выставления счёта
 * @param subscriptionActivationDate дата активации подписки
 */
public record InvoiceIssuedEvent(
        UUID eventId,
        Instant occurredAt,
        UUID invoiceId,
        Long userId,
        UUID subscriptionId,
        SubscriptionType subscriptionType,
        BigDecimal amount,
        LocalDate issuedAt,
        LocalDate subscriptionActivationDate
) {
}
