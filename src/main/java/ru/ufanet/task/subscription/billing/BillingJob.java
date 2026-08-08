package ru.ufanet.task.subscription.billing;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Ежедневно выставляет счета по всем активным подпискам, у которых наступила дата
 * очередного платежа. Обрабатывает подписки батчами, пока очередной батч не окажется
 * неполным — это позволяет за один запуск "догнать" пропущенные счета, если планировщик
 * простаивал дольше одного расчётного периода.
 */
@Component
@ConditionalOnProperty(prefix = "app.scheduling", name = "enabled", matchIfMissing = true)
public class BillingJob {

    private static final Logger log = LoggerFactory.getLogger(BillingJob.class);

    private final BillingBatchProcessor batchProcessor;
    private final BillingProperties billingProperties;
    private final Clock clock;

    public BillingJob(BillingBatchProcessor batchProcessor, BillingProperties billingProperties, Clock clock) {
        this.batchProcessor = batchProcessor;
        this.billingProperties = billingProperties;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.billing.job.cron}")
    public void issueDueInvoices() {
        LocalDate today = LocalDate.now(clock);
        int batchSize = billingProperties.job().batchSize();
        int processedSubscriptions = 0;
        int lastBatchSize;
        do {
            lastBatchSize = batchProcessor.processBatch(today, batchSize);
            processedSubscriptions += lastBatchSize;
        } while (lastBatchSize == batchSize);

        if (processedSubscriptions > 0) {
            log.info("Биллинг за {}: обработано подписок — {}", today, processedSubscriptions);
        }
    }
}
