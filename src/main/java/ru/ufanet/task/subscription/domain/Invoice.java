package ru.ufanet.task.subscription.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import ru.ufanet.task.common.domain.SubscriptionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Счёт, выставленный за один расчётный период активной подписки.
 *
 * <p>Стоимость и тип подписки хранятся в счёте как снимок на момент выставления:
 * если цены в конфигурации изменятся, ранее выставленные счета не должны "переписаться".
 */
@Entity
@Table(name = "invoices")
public class Invoice {

    @Id
    private UUID id;

    @Column(name = "subscription_id", nullable = false)
    private UUID subscriptionId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "issued_at", nullable = false)
    private LocalDate issuedAt;

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "subscription_type", nullable = false, length = 20)
    private SubscriptionType subscriptionType;

    @Column(name = "subscription_activation_date", nullable = false)
    private LocalDate subscriptionActivationDate;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Invoice() {
        // для Hibernate
    }

    private Invoice(UUID id, Subscription subscription, LocalDate issuedAt, BigDecimal amount) {
        this.id = id;
        this.subscriptionId = subscription.getId();
        this.userId = subscription.getUserId();
        this.issuedAt = issuedAt;
        this.amount = amount;
        this.subscriptionType = subscription.getType();
        this.subscriptionActivationDate = subscription.getActivationDate();
    }

    public static Invoice issueFor(Subscription subscription, LocalDate issuedAt, BigDecimal amount) {
        return new Invoice(UUID.randomUUID(), subscription, issuedAt, amount);
    }

    public UUID getId() {
        return id;
    }

    public UUID getSubscriptionId() {
        return subscriptionId;
    }

    public Long getUserId() {
        return userId;
    }

    public LocalDate getIssuedAt() {
        return issuedAt;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public SubscriptionType getSubscriptionType() {
        return subscriptionType;
    }

    public LocalDate getSubscriptionActivationDate() {
        return subscriptionActivationDate;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
