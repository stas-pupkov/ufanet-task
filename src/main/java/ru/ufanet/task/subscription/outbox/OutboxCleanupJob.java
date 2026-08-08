package ru.ufanet.task.subscription.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/**
 * Периодически удаляет уже опубликованные outbox-сообщения, чтобы таблица не росла
 * бесконечно. Неопубликованные сообщения не трогает независимо от возраста.
 */
@Component
@ConditionalOnProperty(prefix = "app.scheduling", name = "enabled", matchIfMissing = true)
public class OutboxCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(OutboxCleanupJob.class);

    private final OutboxRepository outboxRepository;
    private final OutboxProperties properties;
    private final Clock clock;

    public OutboxCleanupJob(OutboxRepository outboxRepository, OutboxProperties properties, Clock clock) {
        this.outboxRepository = outboxRepository;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    @Scheduled(cron = "${app.outbox.cleanup.cron}")
    public void purgePublishedMessages() {
        Instant threshold = clock.instant().minus(properties.cleanup().retention());
        int deleted = outboxRepository.deletePublishedBefore(threshold);
        if (deleted > 0) {
            log.info("Удалено {} опубликованных outbox-сообщений старше {}", deleted, properties.cleanup().retention());
        }
    }
}
