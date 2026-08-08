package ru.ufanet.task.common.web;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import ru.ufanet.task.common.exception.ApplicationException;
import ru.ufanet.task.common.exception.ServiceUnavailableException;

import java.util.List;

/**
 * Единая обработка ошибок API для обоих сервисов. Ответы отдаются в формате
 * {@code ProblemDetail} (RFC 7807), чтобы клиент получал предсказуемую структуру
 * независимо от того, какой сервис обработал запрос.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Обрабатывает доменные исключения, самостоятельно определяющие HTTP-статус.
     *
     * @param ex доменное исключение
     * @return ответ со статусом, специфичным для типа ошибки
     */
    @ExceptionHandler(ApplicationException.class)
    public ResponseEntity<ProblemDetail> handleApplicationException(ApplicationException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(ex.status(), ex.getMessage());
        ResponseEntity.BodyBuilder response = ResponseEntity.status(ex.status());
        if (ex instanceof ServiceUnavailableException unavailable && unavailable.retryAfter() != null) {
            response.header(HttpHeaders.RETRY_AFTER, String.valueOf(unavailable.retryAfter().toSeconds()));
        }
        return response.body(problem);
    }

    /**
     * Обрабатывает ошибки валидации тела запроса ({@code @Valid}).
     *
     * @param ex исключение валидации
     * @return ответ 400 со списком нарушений по полям
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidationException(MethodArgumentNotValidException ex) {
        List<String> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(this::formatFieldError)
                .toList();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Ошибка валидации запроса");
        problem.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(problem);
    }

    /**
     * Обрабатывает ошибки валидации параметров запроса и пути ({@code @RequestParam}, {@code @PathVariable}).
     *
     * @param ex исключение валидации
     * @return ответ 400 со списком нарушений
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(ConstraintViolationException ex) {
        List<String> errors = ex.getConstraintViolations().stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .toList();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Ошибка валидации параметров запроса");
        problem.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(problem);
    }

    /**
     * Обрабатывает синтаксически некорректное тело запроса.
     *
     * @param ex исключение чтения тела запроса
     * @return ответ 400
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleUnreadableBody(HttpMessageNotReadableException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Тело запроса не может быть прочитано");
        return ResponseEntity.badRequest().body(problem);
    }

    /**
     * Обрабатывает запросы с неподдерживаемым типом содержимого.
     *
     * @param ex исключение несоответствия типа содержимого
     * @return ответ 415
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleUnsupportedMediaType(HttpMediaTypeNotSupportedException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNSUPPORTED_MEDIA_TYPE, ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(problem);
    }

    /**
     * Обрабатывает неперехваченные исключения.
     *
     * @param ex возникшее исключение
     * @return ответ 500
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpectedException(Exception ex) {
        log.error("Необработанное исключение", ex);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Внутренняя ошибка сервера");
        return ResponseEntity.internalServerError().body(problem);
    }

    private String formatFieldError(FieldError error) {
        return error.getField() + ": " + error.getDefaultMessage();
    }
}
