package ru.ufanet.task.common.domain;

/**
 * Тип подписки. Используется как сервисом управления подписками, так и кэш-сервисом,
 * поэтому вынесен в общий пакет, а не в один из бизнес-контекстов.
 */
public enum SubscriptionType {

    BASIC,
    PRO
}
