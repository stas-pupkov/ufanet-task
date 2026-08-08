package ru.ufanet.task.subscription.billing;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.ufanet.task.common.domain.SubscriptionType;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Проверяет, что за один запуск {@code BillingJob} "дожимает" бэклог: продолжает забирать
 * батчи, пока очередной не окажется неполным, а не ограничивается одним батчем в сутки.
 */
@ExtendWith(MockitoExtension.class)
class BillingJobTest {

    @Mock
    private BillingBatchProcessor batchProcessor;

    private BillingJob billingJob;
    private LocalDate today;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-03-15T03:00:00Z"), ZoneOffset.UTC);
        today = LocalDate.of(2026, 3, 15);
        BillingProperties properties = new BillingProperties(
                Map.of(SubscriptionType.BASIC, new BigDecimal("100"), SubscriptionType.PRO, new BigDecimal("200")),
                new BillingProperties.Job("0 0 3 * * *", 2)
        );
        billingJob = new BillingJob(batchProcessor, properties, clock);
    }

    @Test
    void stopsRightAfterFirstIncompleteBatch() {
        when(batchProcessor.processBatch(today, 2)).thenReturn(1);

        billingJob.issueDueInvoices();

        verify(batchProcessor, times(1)).processBatch(today, 2);
    }

    @Test
    void keepsPullingBatchesWhileTheyAreFull() {
        when(batchProcessor.processBatch(today, 2)).thenReturn(2, 2, 1);

        billingJob.issueDueInvoices();

        verify(batchProcessor, times(3)).processBatch(today, 2);
    }
}
