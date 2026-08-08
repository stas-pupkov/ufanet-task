package ru.ufanet.task.subscription.outbox;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "app.outbox")
public record OutboxProperties(
        @Valid @NotNull Relay relay,
        @Valid @NotNull Cleanup cleanup
) {

    public record Relay(
            @NotNull Duration fixedDelay,
            @Positive int batchSize,
            @NotNull Duration initialBackoff,
            @NotNull Duration maxBackoff
    ) {
    }

    public record Cleanup(
            @NotBlank String cron,
            @NotNull Duration retention
    ) {
    }
}
