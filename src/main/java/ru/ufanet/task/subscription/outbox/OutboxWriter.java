package ru.ufanet.task.subscription.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import ru.ufanet.task.common.event.EventType;

import java.time.Clock;
import java.util.UUID;

/**
 * Записывает событие в outbox-таблицу. Не имеет собственной транзакции — вызывающая
 * сторона (сервис активации подписки, выставление счёта) должна вызывать этот метод
 * внутри своей транзакции, чтобы бизнес-данные и событие фиксировались атомарно.
 */
@Component
public class OutboxWriter {

    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public OutboxWriter(OutboxRepository outboxRepository, ObjectMapper objectMapper, Clock clock) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public void append(String aggregateType, UUID aggregateId, EventType eventType, Object payload) {
        String json = serialize(payload, eventType);
        OutboxMessage message = OutboxMessage.create(aggregateType, aggregateId, eventType, json, clock.instant());
        outboxRepository.save(message);
    }

    private String serialize(Object payload, EventType eventType) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Не удалось сериализовать событие " + eventType, e);
        }
    }
}
