package ru.ufanet.task.cache.service;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.ufanet.task.cache.domain.InvoicePageSnapshot;
import ru.ufanet.task.cache.domain.SubscriptionSnapshot;
import ru.ufanet.task.cache.domain.UserProfileSnapshot;
import ru.ufanet.task.cache.repository.UserProfileRedisRepository;
import ru.ufanet.task.common.domain.SubscriptionType;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Проверяет сборку профиля из данных репозитория. Поведение circuit breaker (фолбэк на
 * 503 при недоступности Redis) применяется через AOP-прокси и покрыто интеграционным
 * тестом, а не здесь — в юнит-тесте аннотация {@code @CircuitBreaker} не действует.
 */
@ExtendWith(MockitoExtension.class)
class UserProfileServiceTest {

    @Mock
    private UserProfileRedisRepository repository;

    @Mock
    private CircuitBreakerRegistry circuitBreakerRegistry;

    private UserProfileService userProfileService;

    @BeforeEach
    void setUp() {
        userProfileService = new UserProfileService(repository, circuitBreakerRegistry);
    }

    @Test
    void assemblesProfileFromActiveSubscriptionsAndInvoicePage() {
        SubscriptionSnapshot subscription = new SubscriptionSnapshot(SubscriptionType.BASIC, LocalDate.of(2026, 1, 1));
        InvoicePageSnapshot invoicePage = new InvoicePageSnapshot(List.of(), 0);
        when(repository.findActiveSubscriptions(1L)).thenReturn(List.of(subscription));
        when(repository.findInvoicesPage(1L, 0, 20)).thenReturn(invoicePage);

        UserProfileSnapshot profile = userProfileService.getUserProfile(1L, 0, 20);

        assertThat(profile.activeSubscriptions()).containsExactly(subscription);
        assertThat(profile.invoices()).isEqualTo(invoicePage);
    }
}
