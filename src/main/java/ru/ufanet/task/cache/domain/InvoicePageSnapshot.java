package ru.ufanet.task.cache.domain;

import java.util.List;

/**
 * Страница счетов, полученная из Redis.
 *
 * @param content       счета текущей страницы, от самого свежего к самому старому
 * @param totalElements общее количество счетов пользователя
 */
public record InvoicePageSnapshot(
        List<InvoiceSnapshot> content,
        long totalElements
) {
}
