package ru.ufanet.task.cache.resilience;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.listener.MessageListenerContainer;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.stereotype.Component;
import ru.ufanet.task.cache.listener.SubscriptionEventListener;

/**
 * Останавливает и запускает консьюмер событий кэш-сервиса вслед за состоянием circuit
 * breaker {@code redis}.
 *
 * <p>Пока Redis недоступен, нет смысла разбирать очередь: каждое сообщение будет падать,
 * уходить в повторные попытки и в итоге — в dead-letter очередь. Приостановка консьюмера
 * оставляет сообщения в основной очереди нетронутыми; после восстановления Redis они
 * будут обработаны в обычном порядке.
 */
@Component
public class RedisCircuitBreakerListenerCoordinator {

    private static final Logger log = LoggerFactory.getLogger(RedisCircuitBreakerListenerCoordinator.class);

    private final RabbitListenerEndpointRegistry listenerRegistry;

    public RedisCircuitBreakerListenerCoordinator(CircuitBreakerRegistry circuitBreakerRegistry,
                                                    RabbitListenerEndpointRegistry listenerRegistry) {
        this.listenerRegistry = listenerRegistry;
        circuitBreakerRegistry.circuitBreaker("redis").getEventPublisher().onStateTransition(event -> onStateTransition(event.getStateTransition().getToState()));
    }

    private void onStateTransition(CircuitBreaker.State toState) {
        MessageListenerContainer container = listenerRegistry.getListenerContainer(SubscriptionEventListener.LISTENER_ID);
        if (container == null) {
            return;
        }
        if (toState == CircuitBreaker.State.OPEN && container.isRunning()) {
            log.warn("Circuit breaker 'redis' разомкнут — приостанавливаю обработку событий кэш-сервиса");
            container.stop();
        } else if (toState == CircuitBreaker.State.CLOSED && !container.isRunning()) {
            log.info("Circuit breaker 'redis' замкнут — возобновляю обработку событий кэш-сервиса");
            container.start();
        }
    }
}
