package ru.ufanet.task.cache.listener;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import ru.ufanet.task.cache.config.CacheMessagingConfig;
import ru.ufanet.task.cache.domain.InvoiceSnapshot;
import ru.ufanet.task.cache.domain.SubscriptionSnapshot;
import ru.ufanet.task.cache.repository.UserProfileRedisRepository;
import ru.ufanet.task.common.event.EventType;
import ru.ufanet.task.common.event.InvoiceIssuedEvent;
import ru.ufanet.task.common.event.SubscriptionActivatedEvent;
import ru.ufanet.task.common.event.SubscriptionDeactivatedEvent;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Актуализирует проекцию профиля пользователя в Redis по событиям из сервиса подписок.
 *
 * <p>Все операции над Redis, которые выполняет обработчик (перезапись поля в hash,
 * удаление поля, добавление в zset), — идемпотентны сами по себе. Поэтому повторная
 * доставка одного и того же сообщения (например, после сбоя между двумя записями в
 * {@code UserProfileRedisRepository.appendInvoice}) не требует отдельной таблицы
 * дедупликации: повторное применение события просто перезапишет те же данные.
 */
@Component
public class SubscriptionEventListener {

    public static final String LISTENER_ID = "userProfileListener";

    private static final Logger log = LoggerFactory.getLogger(SubscriptionEventListener.class);

    private final UserProfileRedisRepository repository;
    private final ObjectMapper objectMapper;

    public SubscriptionEventListener(UserProfileRedisRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(id = LISTENER_ID, queues = CacheMessagingConfig.QUEUE)
    public void onMessage(Message message) {
        String routingKey = message.getMessageProperties().getReceivedRoutingKey();
        String body = new String(message.getBody(), StandardCharsets.UTF_8);
        EventType eventType = resolveEventType(routingKey);

        switch (eventType) {
            case SUBSCRIPTION_ACTIVATED -> handleActivated(readJson(body, SubscriptionActivatedEvent.class));
            case SUBSCRIPTION_DEACTIVATED -> handleDeactivated(readJson(body, SubscriptionDeactivatedEvent.class));
            case INVOICE_ISSUED -> handleInvoiceIssued(readJson(body, InvoiceIssuedEvent.class));
        }
    }

    private void handleActivated(SubscriptionActivatedEvent event) {
        repository.saveActiveSubscription(event.userId(), SubscriptionSnapshot.from(event));
        log.debug("Применено событие активации подписки userId={}, type={}", event.userId(), event.subscriptionType());
    }

    private void handleDeactivated(SubscriptionDeactivatedEvent event) {
        repository.removeActiveSubscription(event.userId(), event.subscriptionType());
        log.debug("Применено событие деактивации подписки userId={}, type={}", event.userId(), event.subscriptionType());
    }

    private void handleInvoiceIssued(InvoiceIssuedEvent event) {
        repository.appendInvoice(event.userId(), InvoiceSnapshot.from(event));
        log.debug("Применено событие выставления счёта invoiceId={}", event.invoiceId());
    }

    private EventType resolveEventType(String routingKey) {
        return Arrays.stream(EventType.values())
                .filter(type -> type.routingKey().equals(routingKey))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Неизвестный routing key события: " + routingKey));
    }

    private <T> T readJson(String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Не удалось прочитать событие из очереди", e);
        }
    }
}
