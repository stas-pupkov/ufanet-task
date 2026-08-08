package ru.ufanet.task.cache.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.ufanet.task.common.event.EventType;

import java.util.Arrays;
import java.util.List;

/**
 * Очередь, через которую кэш-сервис получает события, объявлена на стороне консьюмера —
 * а не в общем пакете вместе с обменником — так как это деталь конкретного потребителя.
 */
@Configuration
public class CacheMessagingConfig {

    public static final String QUEUE = "cache.user-profile";
    public static final String DEAD_LETTER_QUEUE = "cache.user-profile.dlq";
    private static final String DEAD_LETTER_EXCHANGE = "cache.user-profile.dlx";

    @Bean
    public DirectExchange userProfileDeadLetterExchange() {
        return new DirectExchange(DEAD_LETTER_EXCHANGE);
    }

    @Bean
    public Queue userProfileDeadLetterQueue() {
        return QueueBuilder.durable(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public Binding userProfileDeadLetterBinding() {
        return BindingBuilder.bind(userProfileDeadLetterQueue()).to(userProfileDeadLetterExchange()).with(DEAD_LETTER_QUEUE);
    }

    @Bean
    public Queue userProfileQueue() {
        return QueueBuilder.durable(QUEUE)
                .withArgument("x-dead-letter-exchange", DEAD_LETTER_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", DEAD_LETTER_QUEUE)
                .build();
    }

    /**
     * Привязывает очередь кэш-сервиса сразу ко всем известным типам событий. При появлении
     * нового {@link EventType} привязка добавится автоматически, без правок конфигурации.
     */
    @Bean
    public Declarables userProfileBindings(TopicExchange subscriptionsEventsExchange, Queue userProfileQueue) {
        List<Binding> bindings = Arrays.stream(EventType.values())
                .map(type -> BindingBuilder.bind(userProfileQueue).to(subscriptionsEventsExchange).with(type.routingKey()))
                .toList();
        return new Declarables(bindings);
    }
}
