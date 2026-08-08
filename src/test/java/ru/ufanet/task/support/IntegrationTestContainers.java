package ru.ufanet.task.support;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;

/**
 * Общий набор контейнеров для интеграционных тестов "счастливого пути": поднимаются один
 * раз на весь тестовый прогон и переиспользуются между тестовыми классами, которые
 * реализуют этот интерфейс.
 *
 * <p>Тест, которому нужно останавливать Redis посреди теста (проверка недоступности),
 * не должен реализовывать этот интерфейс — иначе он сломает контейнер для всех остальных
 * тестов. У такого теста должны быть собственные, изолированные контейнеры.
 */
public interface IntegrationTestContainers {

    @Container
    @ServiceConnection
    PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    @ServiceConnection
    RabbitMQContainer RABBITMQ = new RabbitMQContainer("rabbitmq:3-management-alpine");

    @Container
    @ServiceConnection(name = "redis")
    GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
}
