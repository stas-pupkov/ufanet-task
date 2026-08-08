package ru.ufanet.task.common.exception;

import org.springframework.http.HttpStatus;

import java.time.Duration;

/**
 * Зависимость сервиса временно недоступна (например, разомкнут circuit breaker Redis).
 * Содержит рекомендуемое время до повторной попытки для заголовка {@code Retry-After}.
 */
public class ServiceUnavailableException extends ApplicationException {

    private final Duration retryAfter;

    public ServiceUnavailableException(String message, Duration retryAfter, Throwable cause) {
        super(message, cause);
        this.retryAfter = retryAfter;
    }

    public Duration retryAfter() {
        return retryAfter;
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.SERVICE_UNAVAILABLE;
    }
}
