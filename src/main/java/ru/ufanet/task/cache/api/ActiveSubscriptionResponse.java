package ru.ufanet.task.cache.api;

import ru.ufanet.task.cache.domain.SubscriptionSnapshot;
import ru.ufanet.task.common.domain.SubscriptionType;

import java.time.LocalDate;

public record ActiveSubscriptionResponse(
        SubscriptionType type,
        LocalDate activationDate
) {

    public static ActiveSubscriptionResponse from(SubscriptionSnapshot snapshot) {
        return new ActiveSubscriptionResponse(snapshot.type(), snapshot.activationDate());
    }
}
