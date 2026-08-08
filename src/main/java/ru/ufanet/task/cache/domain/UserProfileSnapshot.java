package ru.ufanet.task.cache.domain;

import java.util.List;

/**
 * Профиль пользователя, собранный из проекции в Redis.
 *
 * @param activeSubscriptions активные подписки пользователя
 * @param invoices            страница выставленных счетов
 */
public record UserProfileSnapshot(
        List<SubscriptionSnapshot> activeSubscriptions,
        InvoicePageSnapshot invoices
) {
}
