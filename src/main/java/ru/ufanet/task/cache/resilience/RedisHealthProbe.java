package ru.ufanet.task.cache.resilience;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Периодически пингует Redis через тот же circuit breaker, что и обычные запросы.
 *
 * <p>Без активного опроса контур мог бы застрять в {@code HALF_OPEN}: Resilience4j сам
 * переводит его туда из {@code OPEN} по таймауту, но для перехода в {@code CLOSED} или
 * обратно в {@code OPEN} ему нужны реальные вызовы. Если пользовательских запросов долго
 * не было, первым таким "пробным" вызовом иначе стал бы запрос настоящего пользователя.
 */
@Component
@ConditionalOnProperty(prefix = "app.scheduling", name = "enabled", matchIfMissing = true)
public class RedisHealthProbe {

    private static final Logger log = LoggerFactory.getLogger(RedisHealthProbe.class);

    private final StringRedisTemplate redisTemplate;
    private final CircuitBreaker circuitBreaker;

    public RedisHealthProbe(StringRedisTemplate redisTemplate, CircuitBreakerRegistry circuitBreakerRegistry) {
        this.redisTemplate = redisTemplate;
        this.circuitBreaker = circuitBreakerRegistry.circuitBreaker("redis");
    }

    @Scheduled(fixedDelayString = "${app.redis.health-probe.fixed-delay:5s}")
    public void probe() {
        try {
            circuitBreaker.executeCallable(this::ping);
        } catch (Exception ex) {
            log.debug("Redis health probe завершился ошибкой: {}", ex.getMessage());
        }
    }

    private String ping() {
        return redisTemplate.execute(RedisConnection::ping);
    }
}
