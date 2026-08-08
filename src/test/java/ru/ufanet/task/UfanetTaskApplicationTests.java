package ru.ufanet.task;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.ufanet.task.support.IntegrationTestContainers;

@Testcontainers
@SpringBootTest
class UfanetTaskApplicationTests implements IntegrationTestContainers {

    @Test
    void contextLoads() {
    }
}
