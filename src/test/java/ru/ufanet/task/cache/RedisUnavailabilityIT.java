package ru.ufanet.task.cache;

import com.github.dockerjava.api.DockerClient;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.listener.MessageListenerContainer;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.ufanet.task.cache.listener.SubscriptionEventListener;

import java.time.Duration;

import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Проверяет реакцию на недоступность Redis: контейнеры этого класса не переиспользуются
 * с остальными IT-тестами (не реализует {@code IntegrationTestContainers}) — Redis здесь
 * ставится на паузу посреди теста, что сломало бы соседние тесты, если бы контейнер был
 * общим.
 *
 * <p>Используется {@code docker pause}/{@code unpause}, а не {@code stop}/{@code start}:
 * остановка контейнера освобождает его порт, и при повторном запуске Testcontainers
 * назначит новый — тогда уже созданный {@code RedisConnectionFactory} в контексте
 * приложения продолжит стучаться в старый, несуществующий порт. Пауза замораживает
 * процессы внутри контейнера, не трогая его сетевые настройки.
 *
 * <p>Пороги circuit breaker и интервал health-probe уменьшены только для этого теста —
 * иначе ожидание перехода в OPEN/CLOSED растянулось бы на минуты.
 */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "resilience4j.circuitbreaker.instances.redis.minimumNumberOfCalls=2",
        "resilience4j.circuitbreaker.instances.redis.slidingWindowSize=2",
        "resilience4j.circuitbreaker.instances.redis.waitDurationInOpenState=2s",
        "resilience4j.circuitbreaker.instances.redis.permittedNumberOfCallsInHalfOpenState=2",
        "spring.data.redis.timeout=500ms",
        "app.redis.health-probe.fixed-delay=1s"
})
class RedisUnavailabilityIT {

    private static final DockerClient DOCKER_CLIENT = DockerClientFactory.instance().client();

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbitmq = new RabbitMQContainer("rabbitmq:3-management-alpine");

    @Container
    @ServiceConnection(name = "redis")
    static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @Autowired
    private RabbitListenerEndpointRegistry listenerRegistry;

    @AfterEach
    void ensureRedisIsResumed() {
        try {
            DOCKER_CLIENT.unpauseContainerCmd(redis.getContainerId()).exec();
        } catch (RuntimeException ignored) {
            // контейнер и так не был на паузе — ничего страшного
        }
    }

    @Test
    void returnsServiceUnavailableAndPausesConsumerWhileRedisIsDownThenRecovers() throws Exception {
        long userId = 1L;

        // Прогреваем контур одним успешным запросом, чтобы перед паузой он точно был CLOSED.
        mockMvc.perform(get("/api/v1/users/{userId}", userId)).andExpect(status().isOk());

        DOCKER_CLIENT.pauseContainerCmd(redis.getContainerId()).exec();

        await().atMost(Duration.ofSeconds(30)).until(() ->
                circuitBreakerRegistry.circuitBreaker("redis").getState() == CircuitBreaker.State.OPEN);

        MessageListenerContainer listenerContainer = listenerRegistry.getListenerContainer(SubscriptionEventListener.LISTENER_ID);
        await().atMost(Duration.ofSeconds(5)).until(() -> !listenerContainer.isRunning());

        mockMvc.perform(get("/api/v1/users/{userId}", userId))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().exists("Retry-After"));

        DOCKER_CLIENT.unpauseContainerCmd(redis.getContainerId()).exec();

        await().atMost(Duration.ofSeconds(30)).until(() ->
                circuitBreakerRegistry.circuitBreaker("redis").getState() == CircuitBreaker.State.CLOSED);
        await().atMost(Duration.ofSeconds(5)).until(listenerContainer::isRunning);

        mockMvc.perform(get("/api/v1/users/{userId}", userId)).andExpect(status().isOk());
    }
}
