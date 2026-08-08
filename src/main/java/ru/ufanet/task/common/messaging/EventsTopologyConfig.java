package ru.ufanet.task.common.messaging;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Обменник, через который сервис подписок публикует события, а кэш-сервис их получает.
 *
 * <p>Объявлен в общем пакете, так как является частью контракта между сервисами:
 * обе стороны ссылаются на одно и то же имя обменника.
 */
@Configuration
public class EventsTopologyConfig {

    public static final String EVENTS_EXCHANGE = "subscriptions.events";

    @Bean
    public TopicExchange subscriptionsEventsExchange() {
        return new TopicExchange(EVENTS_EXCHANGE, true, false);
    }
}
