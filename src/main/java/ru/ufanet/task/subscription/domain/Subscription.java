package ru.ufanet.task.subscription.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import ru.ufanet.task.common.domain.SubscriptionType;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Подписка пользователя. У пользователя не может быть больше одной активной подписки —
 * это гарантируется частичным уникальным индексом в БД (см. миграцию V1), а не только
 * проверкой на уровне сервиса.
 */
@Entity
@Table(name = "subscriptions")
public class Subscription {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private SubscriptionType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SubscriptionStatus status;

    @Column(name = "activation_date", nullable = false)
    private LocalDate activationDate;

    /**
     * Якорный день месяца, к которому привязано выставление счетов. Не меняется на
     * протяжении жизни подписки — см. {@link BillingCalendar}.
     */
    @Column(name = "billing_day", nullable = false)
    private int billingDay;

    @Column(name = "next_invoice_date", nullable = false)
    private LocalDate nextInvoiceDate;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Subscription() {
        // для Hibernate
    }

    private Subscription(UUID id, Long userId, SubscriptionType type, LocalDate activationDate) {
        this.id = id;
        this.userId = userId;
        this.type = type;
        this.status = SubscriptionStatus.ACTIVE;
        this.activationDate = activationDate;
        this.billingDay = BillingCalendar.anchorDay(activationDate);
        this.nextInvoiceDate = activationDate;
    }

    public static Subscription activate(Long userId, SubscriptionType type, LocalDate activationDate) {
        return new Subscription(UUID.randomUUID(), userId, type, activationDate);
    }

    public void cancel(Instant cancelledAt) {
        this.status = SubscriptionStatus.CANCELLED;
        this.cancelledAt = cancelledAt;
    }

    public boolean isActive() {
        return status == SubscriptionStatus.ACTIVE;
    }

    /**
     * Сдвигает дату следующего счёта после того, как за текущую дату счёт уже выставлен.
     *
     * @param nextInvoiceDate новая дата следующего счёта
     */
    public void advanceBillingCycle(LocalDate nextInvoiceDate) {
        this.nextInvoiceDate = nextInvoiceDate;
    }

    public UUID getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public SubscriptionType getType() {
        return type;
    }

    public SubscriptionStatus getStatus() {
        return status;
    }

    public LocalDate getActivationDate() {
        return activationDate;
    }

    public int getBillingDay() {
        return billingDay;
    }

    public LocalDate getNextInvoiceDate() {
        return nextInvoiceDate;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
