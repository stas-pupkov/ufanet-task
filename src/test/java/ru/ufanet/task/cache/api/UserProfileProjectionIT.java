package ru.ufanet.task.cache.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.ufanet.task.common.domain.SubscriptionType;
import ru.ufanet.task.support.IntegrationTestContainers;

import java.time.Duration;
import java.time.LocalDate;
import java.util.concurrent.ThreadLocalRandom;

import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Проверяет, что события из сервиса подписок доезжают через RabbitMQ до кэш-сервиса
 * и корректно отражаются в ответе {@code GET /api/v1/users/{id}}, включая пагинацию счетов.
 */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class UserProfileProjectionIT implements IntegrationTestContainers {

    @Autowired
    private MockMvc mockMvc;

    private long userId;

    @BeforeEach
    void setUp() {
        userId = ThreadLocalRandom.current().nextLong(1, 1_000_000_000L);
    }

    @Test
    void projectsActivatedSubscriptionAndFirstInvoiceIntoCache() throws Exception {
        activate(userId, "BASIC");

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                mockMvc.perform(get("/api/v1/users/{userId}", userId))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.activeSubscriptions", hasSize(1)))
                        .andExpect(jsonPath("$.activeSubscriptions[0].type").value("BASIC"))
                        .andExpect(jsonPath("$.invoices.totalElements").value(1)));
    }

    @Test
    void removesSubscriptionAfterDeactivationAndPaginatesInvoicesAcrossSwitches() throws Exception {
        activate(userId, "BASIC");
        awaitInvoiceCount(1);

        deactivate("BASIC");
        activate(userId, "PRO");
        awaitInvoiceCount(2);

        // Активной осталась только PRO — BASIC деактивирована.
        mockMvc.perform(get("/api/v1/users/{userId}", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeSubscriptions", hasSize(1)))
                .andExpect(jsonPath("$.activeSubscriptions[0].type").value("PRO"));

        // Страница 0 размером 1 — самый свежий счёт (по PRO, выставлен последним).
        mockMvc.perform(get("/api/v1/users/{userId}", userId).param("page", "0").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoices.content", hasSize(1)))
                .andExpect(jsonPath("$.invoices.content[0].subscriptionType").value("PRO"))
                .andExpect(jsonPath("$.invoices.totalElements").value(2))
                .andExpect(jsonPath("$.invoices.totalPages").value(2));

        // Страница 1 — более старый счёт (по BASIC).
        mockMvc.perform(get("/api/v1/users/{userId}", userId).param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoices.content", hasSize(1)))
                .andExpect(jsonPath("$.invoices.content[0].subscriptionType").value("BASIC"));
    }

    @Test
    void rejectsPageSizeOutsideAllowedRange() throws Exception {
        mockMvc.perform(get("/api/v1/users/{userId}", userId).param("size", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/users/{userId}", userId).param("size", "101"))
                .andExpect(status().isBadRequest());
    }

    private void awaitInvoiceCount(int expected) {
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                mockMvc.perform(get("/api/v1/users/{userId}", userId))
                        .andExpect(jsonPath("$.invoices.totalElements").value(expected)));
    }

    private void activate(long userId, String type) throws Exception {
        mockMvc.perform(post("/api/v1/users/{userId}/subscriptions", userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type": "%s", "activationDate": "%s"}
                                """.formatted(type, LocalDate.now())))
                .andExpect(status().isCreated());
    }

    private void deactivate(String type) throws Exception {
        mockMvc.perform(delete("/api/v1/users/{userId}/subscriptions/{type}", userId, type))
                .andExpect(status().isNoContent());
    }
}
