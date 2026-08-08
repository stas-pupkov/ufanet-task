package ru.ufanet.task.subscription.outbox;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<OutboxMessage, UUID> {

    /**
     * Забирает батч неотправленных сообщений, готовых к (повторной) публикации,
     * блокируя строки {@code SKIP LOCKED} — безопасно при нескольких инстансах релея.
     *
     * @param now  текущий момент времени
     * @param page параметры батча
     * @return сообщения, готовые к отправке
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select o from OutboxMessage o where o.publishedAt is null and o.nextAttemptAt <= :now order by o.createdAt asc")
    List<OutboxMessage> findBatchForDispatch(@Param("now") Instant now, Pageable page);

    @Modifying
    @Query("delete from OutboxMessage o where o.publishedAt is not null and o.publishedAt < :threshold")
    int deletePublishedBefore(@Param("threshold") Instant threshold);
}
