package ru.ufanet.task.subscription.outbox;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import ru.ufanet.task.common.event.EventType;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Проверяет, что недоступность брокера не приводит к потере события: сообщение остаётся
 * неопубликованным, и для него планируется повторная попытка с растущей задержкой.
 */
@ExtendWith(MockitoExtension.class)
class OutboxRelayTest {

    @Mock
    private OutboxRepository outboxRepository;

    @Mock
    private RabbitTemplate rabbitTemplate;

    private OutboxRelay outboxRelay;
    private Clock clock;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-03-15T12:00:00Z"), ZoneOffset.UTC);
        OutboxProperties properties = new OutboxProperties(
                new OutboxProperties.Relay(Duration.ofSeconds(5), 100, Duration.ofSeconds(5), Duration.ofMinutes(10)),
                new OutboxProperties.Cleanup("0 30 3 * * *", Duration.ofDays(7))
        );
        outboxRelay = new OutboxRelay(outboxRepository, rabbitTemplate, properties, clock);
    }

    @Test
    void marksMessageAsPublishedWhenBrokerConfirmsDelivery() {
        OutboxMessage message = newMessage();
        when(outboxRepository.findBatchForDispatch(any(), any())).thenReturn(List.of(message));
        when(rabbitTemplate.<Boolean>invoke(any())).thenReturn(true);

        outboxRelay.dispatchPendingMessages();

        assertThat(message.getPublishedAt()).isEqualTo(clock.instant());
        assertThat(message.getAttempts()).isZero();
    }

    @Test
    void schedulesRetryWithBackoffWhenBrokerIsUnavailable() {
        OutboxMessage message = newMessage();
        when(outboxRepository.findBatchForDispatch(any(), any())).thenReturn(List.of(message));
        when(rabbitTemplate.<Boolean>invoke(any())).thenThrow(new AmqpException("брокер недоступен"));

        outboxRelay.dispatchPendingMessages();

        assertThat(message.getPublishedAt()).isNull();
        assertThat(message.getAttempts()).isEqualTo(1);
        assertThat(message.getNextAttemptAt()).isEqualTo(clock.instant().plusSeconds(5));
        assertThat(message.getLastError()).contains("брокер недоступен");
    }

    @Test
    void backoffGrowsExponentiallyAndCapsAtConfiguredMaximum() {
        OutboxMessage message = newMessage();
        for (int i = 0; i < 10; i++) {
            message.markFailed("предыдущая ошибка", Duration.ZERO, clock.instant());
        }
        when(outboxRepository.findBatchForDispatch(any(), any())).thenReturn(List.of(message));
        when(rabbitTemplate.<Boolean>invoke(any())).thenThrow(new AmqpException("брокер недоступен"));

        outboxRelay.dispatchPendingMessages();

        assertThat(message.getNextAttemptAt()).isEqualTo(clock.instant().plus(Duration.ofMinutes(10)));
    }

    @Test
    void unconfirmedDeliveryIsTreatedAsFailureEvenWithoutException() {
        OutboxMessage message = newMessage();
        when(outboxRepository.findBatchForDispatch(any(), any())).thenReturn(List.of(message));
        when(rabbitTemplate.<Boolean>invoke(any())).thenReturn(false);

        outboxRelay.dispatchPendingMessages();

        assertThat(message.getPublishedAt()).isNull();
        assertThat(message.getAttempts()).isEqualTo(1);
    }

    private OutboxMessage newMessage() {
        return OutboxMessage.create("SUBSCRIPTION", UUID.randomUUID(), EventType.SUBSCRIPTION_ACTIVATED, "{}", clock.instant());
    }
}
