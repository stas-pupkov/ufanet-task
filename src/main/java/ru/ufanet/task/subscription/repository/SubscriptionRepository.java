package ru.ufanet.task.subscription.repository;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;
import ru.ufanet.task.common.domain.SubscriptionType;
import ru.ufanet.task.subscription.domain.Subscription;
import ru.ufanet.task.subscription.domain.SubscriptionStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

    Optional<Subscription> findByUserIdAndStatus(Long userId, SubscriptionStatus status);

    Optional<Subscription> findByUserIdAndTypeAndStatus(Long userId, SubscriptionType type, SubscriptionStatus status);

    /**
     * Выбирает активные подписки, по которым пора выставить счёт, блокируя строки
     * {@code SKIP LOCKED}. Это делает планировщик безопасным при запуске в нескольких
     * инстансах приложения одновременно: каждый инстанс забирает свой батч, не дожидаясь
     * снятия блокировки с чужих строк.
     *
     * @param status статус подписки (активные)
     * @param today  текущая дата
     * @param page   параметры батча
     * @return подписки, готовые к выставлению очередного счёта
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select s from Subscription s where s.status = :status and s.nextInvoiceDate <= :today order by s.nextInvoiceDate asc")
    List<Subscription> findDueForBilling(@Param("status") SubscriptionStatus status, @Param("today") LocalDate today, Pageable page);
}
