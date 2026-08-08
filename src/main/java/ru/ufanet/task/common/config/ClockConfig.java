package ru.ufanet.task.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Единая точка получения текущего времени. Внедряется в сервисы вместо прямых вызовов
 * {@code LocalDate.now()} / {@code Instant.now()}, чтобы бизнес-логику, зависящую от даты
 * (проверку "не в прошлом", расчёт дат выставления счетов), можно было детерминированно
 * тестировать через {@link java.time.Clock#fixed}.
 *
 * <p>Используется UTC, чтобы дата активации и выставления счетов не зависела от часового
 * пояса конкретного инстанса приложения.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
