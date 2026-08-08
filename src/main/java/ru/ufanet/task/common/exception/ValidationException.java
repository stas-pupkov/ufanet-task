package ru.ufanet.task.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Нарушено бизнес-правило, которое невозможно выразить аннотациями Bean Validation
 * (например, требует сравнения с "текущей датой" из внедрённого {@link java.time.Clock}).
 */
public class ValidationException extends ApplicationException {

    public ValidationException(String message) {
        super(message);
    }

    @Override
    public HttpStatus status() {
        return HttpStatus.BAD_REQUEST;
    }
}
