package ru.ufanet.task.subscription.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubscriptionServiceTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private InvoiceIssuer invoiceIssuer;

    @Mock
    private OutboxWriter outboxWriter;

    private SubscriptionService subscriptionService;
    private Clock clock;
    private LocalDate today;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-03-15T00:00:00Z"), ZoneOffset.UTC);
        today = LocalDate.of(2026, 3, 15);
        subscriptionService = new SubscriptionService(subscriptionRepository, invoiceIssuer, outboxWriter, clock);
    }

    @Test
    void activatesSubscriptionAndIssuesFirstInvoice() {
        when(subscriptionRepository.findByUserIdAndStatus(1L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());

        Subscription subscription = subscriptionService.activate(1L, SubscriptionType.BASIC, today);

        assertThat(subscription.getUserId()).isEqualTo(1L);
        assertThat(subscription.getType()).isEqualTo(SubscriptionType.BASIC);
        assertThat(subscription.getActivationDate()).isEqualTo(today);
        assertThat(subscription.isActive()).isTrue();

        verify(subscriptionRepository).save(subscription);
        verify(subscriptionRepository).flush();
        verify(invoiceIssuer).issueDueInvoices(subscription, today);

        ArgumentCaptor<SubscriptionActivatedEvent> eventCaptor = ArgumentCaptor.forClass(SubscriptionActivatedEvent.class);
        verify(outboxWriter).append(eq("SUBSCRIPTION"), eq(subscription.getId()), eq(EventType.SUBSCRIPTION_ACTIVATED), eventCaptor.capture());
        assertThat(eventCaptor.getValue().userId()).isEqualTo(1L);
        assertThat(eventCaptor.getValue().subscriptionType()).isEqualTo(SubscriptionType.BASIC);
    }

    @Test
    void rejectsActivationWithPastDate() {
        LocalDate yesterday = today.minusDays(1);

        assertThatThrownBy(() -> subscriptionService.activate(1L, SubscriptionType.BASIC, yesterday))
                .isInstanceOf(ValidationException.class);

        verifyNoInteractions(subscriptionRepository, invoiceIssuer, outboxWriter);
    }

    @Test
    void rejectsActivationWhenUserAlreadyHasActiveSubscription() {
        Subscription existing = Subscription.activate(1L, SubscriptionType.PRO, today.minusMonths(1));
        when(subscriptionRepository.findByUserIdAndStatus(1L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> subscriptionService.activate(1L, SubscriptionType.BASIC, today))
                .isInstanceOf(ConflictException.class);

        verify(subscriptionRepository, never()).save(any());
        verifyNoInteractions(invoiceIssuer, outboxWriter);
    }

    @Test
    void translatesConcurrentActivationRaceIntoConflict() {
        when(subscriptionRepository.findByUserIdAndStatus(1L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());
        doThrow(new DataIntegrityViolationException("duplicate key")).when(subscriptionRepository).flush();

        assertThatThrownBy(() -> subscriptionService.activate(1L, SubscriptionType.BASIC, today))
                .isInstanceOf(ConflictException.class);

        verifyNoInteractions(invoiceIssuer, outboxWriter);
    }

    @Test
    void deactivatesActiveSubscription() {
        Subscription subscription = Subscription.activate(1L, SubscriptionType.BASIC, today.minusMonths(1));
        when(subscriptionRepository.findByUserIdAndTypeAndStatus(1L, SubscriptionType.BASIC, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.of(subscription));

        subscriptionService.deactivate(1L, SubscriptionType.BASIC);

        assertThat(subscription.getStatus()).isEqualTo(SubscriptionStatus.CANCELLED);
        assertThat(subscription.getCancelledAt()).isEqualTo(clock.instant());

        ArgumentCaptor<SubscriptionDeactivatedEvent> eventCaptor = ArgumentCaptor.forClass(SubscriptionDeactivatedEvent.class);
        verify(outboxWriter).append(eq("SUBSCRIPTION"), eq(subscription.getId()), eq(EventType.SUBSCRIPTION_DEACTIVATED), eventCaptor.capture());
        assertThat(eventCaptor.getValue().subscriptionType()).isEqualTo(SubscriptionType.BASIC);
    }

    @Test
    void deactivationOfMissingSubscriptionThrowsNotFound() {
        when(subscriptionRepository.findByUserIdAndTypeAndStatus(1L, SubscriptionType.BASIC, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> subscriptionService.deactivate(1L, SubscriptionType.BASIC))
                .isInstanceOf(ResourceNotFoundException.class);

        verifyNoInteractions(outboxWriter);
    }
}
