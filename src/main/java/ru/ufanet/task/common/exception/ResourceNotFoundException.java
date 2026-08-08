package ru.ufanet.task.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Запрошенный ресурс не найден.
 */
public class ResourceNotFoundException extends ApplicationException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.NOT_FOUND;
    }
}
