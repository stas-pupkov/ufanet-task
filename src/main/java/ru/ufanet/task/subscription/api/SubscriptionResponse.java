package ru.ufanet.task.subscription.api;

import ru.ufanet.task.common.domain.SubscriptionType;
import ru.ufanet.task.subscription.domain.Subscription;
import ru.ufanet.task.subscription.domain.SubscriptionStatus;

import java.time.LocalDate;
import java.util.UUID;

/**
 * @param id             идентификатор подписки
 * @param userId         идентификатор пользователя
 * @param type           тип подписки
 * @param status         статус подписки
 * @param activationDate дата активации
 * @param nextInvoiceDate дата следующего счёта
 */
public record SubscriptionResponse(
        UUID id,
        Long userId,
        SubscriptionType type,
        SubscriptionStatus status,
        LocalDate activationDate,
        LocalDate nextInvoiceDate
) {

    public static SubscriptionResponse from(Subscription subscription) {
        return new SubscriptionResponse(
                subscription.getId(),
                subscription.getUserId(),
                subscription.getType(),
                subscription.getStatus(),
                subscription.getActivationDate(),
                subscription.getNextInvoiceDate()
        );
    }
}
