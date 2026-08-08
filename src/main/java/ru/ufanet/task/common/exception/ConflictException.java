package ru.ufanet.task.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Запрос противоречит текущему состоянию ресурса (например, у пользователя уже есть
 * активная подписка).
 */
public class ConflictException extends ApplicationException {

    public ConflictException(String message) {
        super(message);
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.CONFLICT;
    }
}
