package ru.ufanet.task.subscription.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.ufanet.task.common.domain.SubscriptionType;
import ru.ufanet.task.subscription.domain.SubscriptionStatus;
import ru.ufanet.task.subscription.repository.InvoiceRepository;
import ru.ufanet.task.subscription.repository.SubscriptionRepository;
import ru.ufanet.task.support.IntegrationTestContainers;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Сквозные сценарии активации и деактивации подписки через реальные PostgreSQL и RabbitMQ.
 */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class SubscriptionLifecycleIT implements IntegrationTestContainers {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private InvoiceRepository invoiceRepository;

    private long userId;

    @BeforeEach
    void setUp() {
        userId = ThreadLocalRandom.current().nextLong(1, 1_000_000_000L);
    }

    @Test
    void activatesSubscriptionAndIssuesFirstInvoiceImmediately() throws Exception {
        activate(userId, "BASIC", LocalDate.now())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("BASIC"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        assertThat(subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE)).isPresent();
        long invoiceCount = invoiceRepository.findAll().stream().filter(invoice -> invoice.getUserId().equals(userId)).count();
        assertThat(invoiceCount).isEqualTo(1);
    }

    @Test
    void rejectsActivationDateInThePast() throws Exception {
        activate(userId, "BASIC", LocalDate.now().minusDays(1))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsSecondActiveSubscriptionForSameUser() throws Exception {
        activate(userId, "BASIC", LocalDate.now()).andExpect(status().isCreated());

        activate(userId, "PRO", LocalDate.now())
                .andExpect(status().isConflict());
    }

    @Test
    void deactivatesActiveSubscriptionAndAllowsReactivationWithAnotherType() throws Exception {
        activate(userId, "BASIC", LocalDate.now()).andExpect(status().isCreated());

        mockMvc.perform(delete("/api/v1/users/{userId}/subscriptions/{type}", userId, SubscriptionType.BASIC))
                .andExpect(status().isNoContent());

        activate(userId, "PRO", LocalDate.now()).andExpect(status().isCreated());
    }

    @Test
    void deactivatingSubscriptionThatDoesNotExistReturnsNotFound() throws Exception {
        mockMvc.perform(delete("/api/v1/users/{userId}/subscriptions/{type}", userId, SubscriptionType.BASIC))
                .andExpect(status().isNotFound());
    }

    @Test
    void onlyOneOfTwoConcurrentActivationsForSameUserSucceeds() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Callable<Integer>> requests = List.of(
                    () -> performActivate(userId, "BASIC"),
                    () -> performActivate(userId, "PRO")
            );
            List<Future<Integer>> results = executor.invokeAll(requests);
            List<Integer> statuses = results.stream().map(this::getStatus).toList();

            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
            assertThat(subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE)).isPresent();
        } finally {
            executor.shutdown();
        }
    }

    private Integer getStatus(Future<Integer> future) {
        try {
            return future.get();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private int performActivate(long userId, String type) throws Exception {
        return activate(userId, type, LocalDate.now()).andReturn().getResponse().getStatus();
    }

    private org.springframework.test.web.servlet.ResultActions activate(long userId, String type, LocalDate activationDate) throws Exception {
        return mockMvc.perform(post("/api/v1/users/{userId}/subscriptions", userId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"type": "%s", "activationDate": "%s"}
                        """.formatted(type, activationDate)));
    }
}
