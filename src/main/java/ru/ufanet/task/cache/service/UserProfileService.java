package ru.ufanet.task.cache.service;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.stereotype.Service;
import ru.ufanet.task.cache.domain.InvoicePageSnapshot;
import ru.ufanet.task.cache.domain.SubscriptionSnapshot;
import ru.ufanet.task.cache.domain.UserProfileSnapshot;
import ru.ufanet.task.cache.repository.UserProfileRedisRepository;
import ru.ufanet.task.common.exception.ServiceUnavailableException;

import java.time.Duration;
import java.util.List;

/**
 * Читает профиль пользователя из Redis. Обе операции чтения (активные подписки и
 * страница счетов) выполняются под одним circuit breaker — если Redis недоступен, обе
 * должны отказать быстро и одинаково, а не наполовину успешно вернуть частичные данные.
 */
@Service
public class UserProfileService {

    static final String CIRCUIT_BREAKER_NAME = "redis";

    private final UserProfileRedisRepository repository;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    public UserProfileService(UserProfileRedisRepository repository, CircuitBreakerRegistry circuitBreakerRegistry) {
        this.repository = repository;
        this.circuitBreakerRegistry = circuitBreakerRegistry;
    }

    @CircuitBreaker(name = CIRCUIT_BREAKER_NAME, fallbackMethod = "fallbackWhenRedisUnavailable")
    public UserProfileSnapshot getUserProfile(Long userId, int page, int size) {
        List<SubscriptionSnapshot> activeSubscriptions = repository.findActiveSubscriptions(userId);
        InvoicePageSnapshot invoices = repository.findInvoicesPage(userId, page, size);
        return new UserProfileSnapshot(activeSubscriptions, invoices);
    }

    @SuppressWarnings("unused")
    private UserProfileSnapshot fallbackWhenRedisUnavailable(Long userId, int page, int size, Throwable cause) {
        throw new ServiceUnavailableException("Кэш-сервис временно недоступен, повторите запрос позже", retryAfter(), cause);
    }

    private Duration retryAfter() {
        CircuitBreakerConfig config = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME).getCircuitBreakerConfig();
        long waitMillis = config.getWaitIntervalFunctionInOpenState().apply(1);
        return Duration.ofMillis(waitMillis);
    }
}
