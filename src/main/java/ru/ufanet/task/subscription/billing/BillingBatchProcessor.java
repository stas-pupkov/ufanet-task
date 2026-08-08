package ru.ufanet.task.subscription.billing;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.ufanet.task.subscription.domain.Subscription;
import ru.ufanet.task.subscription.domain.SubscriptionStatus;
import ru.ufanet.task.subscription.repository.SubscriptionRepository;

import java.time.LocalDate;
import java.util.List;

/**
 * Обрабатывает один батч подписок, готовых к выставлению счёта, в отдельной транзакции.
 * Выделен в отдельный бин (а не метод в {@code BillingJob}), чтобы {@code @Transactional}
 * применялся через Spring-прокси, а не терялся из-за вызова "самого себя" внутри цикла.
 */
@Component
class BillingBatchProcessor {

    private final SubscriptionRepository subscriptionRepository;
    private final InvoiceIssuer invoiceIssuer;

    BillingBatchProcessor(SubscriptionRepository subscriptionRepository, InvoiceIssuer invoiceIssuer) {
        this.subscriptionRepository = subscriptionRepository;
        this.invoiceIssuer = invoiceIssuer;
    }

    @Transactional
    public int processBatch(LocalDate today, int batchSize) {
        List<Subscription> due = subscriptionRepository.findDueForBilling(
                SubscriptionStatus.ACTIVE, today, PageRequest.of(0, batchSize));
        for (Subscription subscription : due) {
            invoiceIssuer.issueDueInvoices(subscription, today);
        }
        return due.size();
    }
}
