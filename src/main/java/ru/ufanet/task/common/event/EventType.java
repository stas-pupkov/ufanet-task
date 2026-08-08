package ru.ufanet.task.common.event;

/**
 * Типы событий, которыми обмениваются сервис подписок и кэш-сервис через RabbitMQ.
 *
 * <p>Значение {@link #routingKey()} используется и продюсером (outbox), и консьюмером
 * (привязка очереди кэш-сервиса) — это единственный источник истины для маршрутизации,
 * благодаря чему топология на обеих сторонах не может рассинхронизироваться.
 */
public enum EventType {

    SUBSCRIPTION_ACTIVATED("subscription.activated"),
    SUBSCRIPTION_DEACTIVATED("subscription.deactivated"),
    INVOICE_ISSUED("invoice.issued");

    private final String routingKey;

    EventType(String routingKey) {
        this.routingKey = routingKey;
    }

    public String routingKey() {
        return routingKey;
    }
}
