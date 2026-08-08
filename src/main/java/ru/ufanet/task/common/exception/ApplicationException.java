package ru.ufanet.task.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Базовое доменное исключение, самостоятельно определяющее HTTP-статус ответа.
 *
 * <p>Позволяет {@code GlobalExceptionHandler} обрабатывать все доменные ошибки единообразно,
 * не разбираясь в конкретном типе исключения.
 */
public abstract class ApplicationException extends RuntimeException {

    protected ApplicationException(String message) {
        super(message);
    }

    protected ApplicationException(String message, Throwable cause) {
        super(message, cause);
    }

    public abstract HttpStatus status();
}
