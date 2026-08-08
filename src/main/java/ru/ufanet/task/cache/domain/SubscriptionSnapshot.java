package ru.ufanet.task.cache.domain;

import ru.ufanet.task.common.domain.SubscriptionType;
import ru.ufanet.task.common.event.SubscriptionActivatedEvent;

import java.time.LocalDate;

/**
 * Снимок активной подписки, актуализируемый по событиям {@code subscription.activated}
 * и {@code subscription.deactivated}.
 */
public record SubscriptionSnapshot(
        SubscriptionType type,
        LocalDate activationDate
) {

    public static SubscriptionSnapshot from(SubscriptionActivatedEvent event) {
        return new SubscriptionSnapshot(event.subscriptionType(), event.activationDate());
    }
}
