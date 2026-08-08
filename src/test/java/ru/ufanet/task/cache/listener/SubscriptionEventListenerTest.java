package ru.ufanet.task.cache.listener;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import ru.ufanet.task.cache.domain.InvoiceSnapshot;
import ru.ufanet.task.cache.domain.SubscriptionSnapshot;
import ru.ufanet.task.cache.repository.UserProfileRedisRepository;
import ru.ufanet.task.common.domain.SubscriptionType;
import ru.ufanet.task.common.event.EventType;
import ru.ufanet.task.common.event.InvoiceIssuedEvent;
import ru.ufanet.task.common.event.SubscriptionActivatedEvent;
import ru.ufanet.task.common.event.SubscriptionDeactivatedEvent;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class SubscriptionEventListenerTest {

    @Mock
    private UserProfileRedisRepository repository;

    private ObjectMapper objectMapper;
    private SubscriptionEventListener listener;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        listener = new SubscriptionEventListener(repository, objectMapper);
    }

    @Test
    void appliesSubscriptionActivatedEvent() {
        SubscriptionActivatedEvent event = new SubscriptionActivatedEvent(
                UUID.randomUUID(), Instant.now(), 1L, UUID.randomUUID(), SubscriptionType.BASIC, LocalDate.of(2026, 3, 15));

        listener.onMessage(messageFor(EventType.SUBSCRIPTION_ACTIVATED, event));

        verify(repository).saveActiveSubscription(eq(1L), eq(SubscriptionSnapshot.from(event)));
    }

    @Test
    void appliesSubscriptionDeactivatedEvent() {
        SubscriptionDeactivatedEvent event = new SubscriptionDeactivatedEvent(
                UUID.randomUUID(), Instant.now(), 1L, UUID.randomUUID(), SubscriptionType.PRO);

        listener.onMessage(messageFor(EventType.SUBSCRIPTION_DEACTIVATED, event));

        verify(repository).removeActiveSubscription(1L, SubscriptionType.PRO);
    }

    @Test
    void appliesInvoiceIssuedEvent() {
        InvoiceIssuedEvent event = new InvoiceIssuedEvent(
                UUID.randomUUID(), Instant.now(), UUID.randomUUID(), 1L, UUID.randomUUID(),
                SubscriptionType.BASIC, new BigDecimal("100"), LocalDate.of(2026, 3, 15), LocalDate.of(2026, 1, 15));

        listener.onMessage(messageFor(EventType.INVOICE_ISSUED, event));

        verify(repository).appendInvoice(eq(1L), eq(InvoiceSnapshot.from(event)));
    }

    @Test
    void rejectsMessageWithUnknownRoutingKey() {
        MessageProperties properties = new MessageProperties();
        properties.setReceivedRoutingKey("unknown.event");
        Message message = new Message("{}".getBytes(StandardCharsets.UTF_8), properties);

        assertThatThrownBy(() -> listener.onMessage(message)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }

    private Message messageFor(EventType type, Object payload) {
        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(payload);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
        MessageProperties properties = new MessageProperties();
        properties.setReceivedRoutingKey(type.routingKey());
        return new Message(body, properties);
    }
}
