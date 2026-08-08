package ru.ufanet.task.common.event;

import ru.ufanet.task.common.domain.SubscriptionType;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Подписка активирована.
 *
 * @param eventId          идентификатор события
 * @param occurredAt       момент возникновения события
 * @param userId           идентификатор пользователя
 * @param subscriptionId   идентификатор подписки
 * @param subscriptionType тип подписки
 * @param activationDate   дата активации подписки
 */
public record SubscriptionActivatedEvent(
        UUID eventId,
        Instant occurredAt,
        Long userId,
        UUID subscriptionId,
        SubscriptionType subscriptionType,
        LocalDate activationDate
) {
}
