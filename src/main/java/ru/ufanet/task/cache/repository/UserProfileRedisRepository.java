package ru.ufanet.task.cache.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Repository;
import ru.ufanet.task.cache.domain.InvoicePageSnapshot;
import ru.ufanet.task.cache.domain.InvoiceSnapshot;
import ru.ufanet.task.cache.domain.SubscriptionSnapshot;
import ru.ufanet.task.common.domain.SubscriptionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Хранит проекцию профиля пользователя в Redis.
 *
 * <p>Структуры данных:
 * <ul>
 *     <li>{@code user:{id}:subscriptions} — hash, поле = тип подписки, значение = JSON
 *     снимка активной подписки. При деактивации поле удаляется;</li>
 *     <li>{@code user:{id}:invoices:index} — zset, member = id счёта, score = дата
 *     выставления (epoch day), используется для пагинации "от новых к старым";</li>
 *     <li>{@code user:{id}:invoices:data} — hash, поле = id счёта, значение = JSON счёта.</li>
 * </ul>
 *
 * <p>Запись счёта — это две отдельные команды (не в MULTI/EXEC): атомарность здесь не
 * нужна, так как обе операции идемпотентны, а слушатель подтверждает сообщение брокеру
 * только после того, как обе успешно выполнены. Если процесс упадёт между ними, сообщение
 * останется неподтверждённым и будет обработано повторно, восстановив консистентность.
 */
@Repository
public class UserProfileRedisRepository {

    private final HashOperations<String, String, String> hashOps;
    private final ZSetOperations<String, String> zSetOps;
    private final ObjectMapper objectMapper;

    public UserProfileRedisRepository(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.hashOps = redisTemplate.opsForHash();
        this.zSetOps = redisTemplate.opsForZSet();
        this.objectMapper = objectMapper;
    }

    public void saveActiveSubscription(Long userId, SubscriptionSnapshot snapshot) {
        hashOps.put(subscriptionsKey(userId), snapshot.type().name(), writeJson(snapshot));
    }

    public void removeActiveSubscription(Long userId, SubscriptionType type) {
        hashOps.delete(subscriptionsKey(userId), type.name());
    }

    public List<SubscriptionSnapshot> findActiveSubscriptions(Long userId) {
        return hashOps.values(subscriptionsKey(userId)).stream()
                .map(value -> readJson(value, SubscriptionSnapshot.class))
                .toList();
    }

    public void appendInvoice(Long userId, InvoiceSnapshot snapshot) {
        double score = snapshot.issuedAt().toEpochDay();
        String invoiceId = snapshot.invoiceId().toString();
        zSetOps.add(invoicesIndexKey(userId), invoiceId, score);
        hashOps.put(invoicesDataKey(userId), invoiceId, writeJson(snapshot));
    }

    public InvoicePageSnapshot findInvoicesPage(Long userId, int page, int size) {
        String indexKey = invoicesIndexKey(userId);
        Long total = zSetOps.zCard(indexKey);
        long totalElements = total == null ? 0 : total;
        if (totalElements == 0) {
            return new InvoicePageSnapshot(List.of(), 0);
        }

        long start = (long) page * size;
        long end = start + size - 1;
        Set<String> orderedInvoiceIds = zSetOps.reverseRange(indexKey, start, end);
        if (orderedInvoiceIds == null || orderedInvoiceIds.isEmpty()) {
            return new InvoicePageSnapshot(List.of(), totalElements);
        }

        List<String> invoiceIds = new ArrayList<>(orderedInvoiceIds);
        List<String> rawValues = hashOps.multiGet(invoicesDataKey(userId), invoiceIds);
        List<InvoiceSnapshot> content = rawValues.stream()
                .filter(Objects::nonNull)
                .map(value -> readJson(value, InvoiceSnapshot.class))
                .toList();
        return new InvoicePageSnapshot(content, totalElements);
    }

    private String subscriptionsKey(Long userId) {
        return "user:%d:subscriptions".formatted(userId);
    }

    private String invoicesIndexKey(Long userId) {
        return "user:%d:invoices:index".formatted(userId);
    }

    private String invoicesDataKey(Long userId) {
        return "user:%d:invoices:data".formatted(userId);
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Не удалось сериализовать значение для Redis", e);
        }
    }

    private <T> T readJson(String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Не удалось десериализовать значение из Redis", e);
        }
    }
}
