package ru.ufanet.task.subscription.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.ufanet.task.common.messaging.EventsTopologyConfig;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Публикует накопленные в outbox события в RabbitMQ.
 *
 * <p>Батч обрабатывается в одной транзакции — это принципиально: блокировка строк
 * {@code SKIP LOCKED}, взятая при выборке батча, должна удерживаться на всё время его
 * публикации, иначе другой инстанс relay сможет забрать те же строки, пока этот ещё не
 * закончил их обрабатывать. Ошибка публикации отдельного сообщения перехватывается внутри
 * цикла, поэтому не приводит к откату уже успешно обработанных сообщений батча.
 *
 * <p>Плата за эту гарантию — транзакция БД остаётся открытой на время сетевого вызова
 * брокера. При разумном размере батча и таймауте подтверждения это приемлемо; для более
 * высокой нагрузки стоило бы разделить выборку и публикацию, например через {@code SELECT
 * FOR UPDATE SKIP LOCKED} с явным сохранением "заявки" на обработку.
 */
@Component
@ConditionalOnProperty(prefix = "app.scheduling", name = "enabled", matchIfMissing = true)
public class OutboxRelay {

    private static final long CONFIRM_TIMEOUT_MILLIS = 5_000L;
    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;
    private final OutboxProperties properties;
    private final Clock clock;

    public OutboxRelay(OutboxRepository outboxRepository, RabbitTemplate rabbitTemplate, OutboxProperties properties, Clock clock) {
        this.outboxRepository = outboxRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    @Scheduled(fixedDelayString = "${app.outbox.relay.fixed-delay}")
    public void dispatchPendingMessages() {
        Instant now = clock.instant();
        List<OutboxMessage> batch = outboxRepository.findBatchForDispatch(now, PageRequest.of(0, properties.relay().batchSize()));
        for (OutboxMessage message : batch) {
            dispatch(message, now);
        }
    }

    private void dispatch(OutboxMessage message, Instant now) {
        try {
            boolean confirmed = Boolean.TRUE.equals(rabbitTemplate.invoke(operations -> {
                operations.convertAndSend(EventsTopologyConfig.EVENTS_EXCHANGE, message.getEventType().routingKey(), message.getPayload());
                return operations.waitForConfirms(CONFIRM_TIMEOUT_MILLIS);
            }));
            if (confirmed) {
                message.markPublished(now);
            } else {
                log.warn("Брокер не подтвердил публикацию outbox-сообщения id={}", message.getId());
                message.markFailed("Брокер не подтвердил публикацию сообщения", nextBackoff(message.getAttempts()), now);
            }
        } catch (AmqpException ex) {
            log.warn("Не удалось опубликовать outbox-сообщение id={}, попытка #{}: {}", message.getId(), message.getAttempts() + 1, ex.getMessage());
            message.markFailed(ex.getMessage(), nextBackoff(message.getAttempts()), now);
        }
    }

    private Duration nextBackoff(int attempts) {
        Duration backoff = properties.relay().initialBackoff().multipliedBy(1L << Math.min(attempts, 20));
        return backoff.compareTo(properties.relay().maxBackoff()) > 0 ? properties.relay().maxBackoff() : backoff;
    }
}
