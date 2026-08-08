package ru.ufanet.task.common.event;

import ru.ufanet.task.common.domain.SubscriptionType;

import java.time.Instant;
import java.util.UUID;

/**
 * Подписка деактивирована.
 *
 * @param eventId          идентификатор события
 * @param occurredAt       момент возникновения события
 * @param userId           идентификатор пользователя
 * @param subscriptionId   идентификатор подписки
 * @param subscriptionType тип подписки
 */
public record SubscriptionDeactivatedEvent(
        UUID eventId,
        Instant occurredAt,
        Long userId,
        UUID subscriptionId,
        SubscriptionType subscriptionType
) {
}
