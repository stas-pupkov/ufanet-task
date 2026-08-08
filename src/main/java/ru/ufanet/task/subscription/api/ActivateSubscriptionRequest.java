package ru.ufanet.task.subscription.api;

import jakarta.validation.constraints.NotNull;
import ru.ufanet.task.common.domain.SubscriptionType;

import java.time.LocalDate;

/**
 * Запрос на активацию подписки.
 *
 * <p>Проверка "дата активации не может быть в прошлом" выполняется не здесь, а в
 * {@code SubscriptionService} через внедрённый {@code Clock} — это бизнес-правило,
 * а не структурная проверка формата запроса, и оно должно быть тестируемо без привязки
 * к системным часам.
 *
 * @param type           тип подписки
 * @param activationDate дата активации (yyyy-MM-dd)
 */
public record ActivateSubscriptionRequest(
        @NotNull(message = "Тип подписки обязателен") SubscriptionType type,
        @NotNull(message = "Дата активации обязательна") LocalDate activationDate
) {
}
