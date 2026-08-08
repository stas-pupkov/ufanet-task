package ru.ufanet.task.subscription.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.ufanet.task.common.domain.SubscriptionType;
import ru.ufanet.task.common.event.EventType;
import ru.ufanet.task.common.event.SubscriptionActivatedEvent;
import ru.ufanet.task.common.event.SubscriptionDeactivatedEvent;
import ru.ufanet.task.common.exception.ConflictException;
import ru.ufanet.task.common.exception.ResourceNotFoundException;
import ru.ufanet.task.common.exception.ValidationException;
import ru.ufanet.task.subscription.billing.InvoiceIssuer;
import ru.ufanet.task.subscription.domain.Subscription;
import ru.ufanet.task.subscription.domain.SubscriptionStatus;
import ru.ufanet.task.subscription.outbox.OutboxWriter;
import ru.ufanet.task.subscription.repository.SubscriptionRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

@Service
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final InvoiceIssuer invoiceIssuer;
    private final OutboxWriter outboxWriter;
    private final Clock clock;

    public SubscriptionService(SubscriptionRepository subscriptionRepository, InvoiceIssuer invoiceIssuer,
                                OutboxWriter outboxWriter, Clock clock) {
        this.subscriptionRepository = subscriptionRepository;
        this.invoiceIssuer = invoiceIssuer;
        this.outboxWriter = outboxWriter;
        this.clock = clock;
    }

    /**
     * Активирует подписку и сразу выставляет по ней первый счёт — дожидаться ближайшего
     * запуска планировщика не нужно.
     *
     * @param userId         идентификатор пользователя
     * @param type           тип подписки
     * @param activationDate дата активации
     * @return активированная подписка
     */
    @Transactional
    public Subscription activate(Long userId, SubscriptionType type, LocalDate activationDate) {
        LocalDate today = LocalDate.now(clock);
        if (activationDate.isBefore(today)) {
            throw new ValidationException("Дата активации не может быть в прошлом");
        }

        subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE).ifPresent(existing -> {
            throw new ConflictException("У пользователя уже есть активная подписка типа " + existing.getType());
        });

        Subscription subscription = Subscription.activate(userId, type, activationDate);
        persistNewSubscription(subscription);

        outboxWriter.append("SUBSCRIPTION", subscription.getId(), EventType.SUBSCRIPTION_ACTIVATED, toActivatedEvent(subscription));
        invoiceIssuer.issueDueInvoices(subscription, today);

        return subscription;
    }

    @Transactional
    public void deactivate(Long userId, SubscriptionType type) {
        Subscription subscription = subscriptionRepository.findByUserIdAndTypeAndStatus(userId, type, SubscriptionStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "У пользователя %d нет активной подписки типа %s".formatted(userId, type)));

        subscription.cancel(clock.instant());
        outboxWriter.append("SUBSCRIPTION", subscription.getId(), EventType.SUBSCRIPTION_DEACTIVATED, toDeactivatedEvent(subscription));
    }

    /**
     * Проверка выше отсекает очевидные конфликты, но не защищает от гонки двух
     * параллельных запросов активации для одного пользователя — оба могут пройти её
     * до вставки. Последний рубеж — частичный уникальный индекс в БД; здесь мы
     * принудительно вызываем {@code flush()}, чтобы проверить его немедленно и перевести
     * нарушение в понятный клиенту 409, а не в ошибку коммита транзакции позже.
     */
    private void persistNewSubscription(Subscription subscription) {
        try {
            subscriptionRepository.save(subscription);
            subscriptionRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("У пользователя уже есть активная подписка");
        }
    }

    private SubscriptionActivatedEvent toActivatedEvent(Subscription subscription) {
        return new SubscriptionActivatedEvent(
                UUID.randomUUID(),
                clock.instant(),
                subscription.getUserId(),
                subscription.getId(),
                subscription.getType(),
                subscription.getActivationDate()
        );
    }

    private SubscriptionDeactivatedEvent toDeactivatedEvent(Subscription subscription) {
        return new SubscriptionDeactivatedEvent(
                UUID.randomUUID(),
                clock.instant(),
                subscription.getUserId(),
                subscription.getId(),
                subscription.getType()
        );
    }
}
