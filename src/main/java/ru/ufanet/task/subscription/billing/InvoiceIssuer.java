package ru.ufanet.task.subscription.billing;

import org.springframework.stereotype.Component;
import ru.ufanet.task.common.event.EventType;
import ru.ufanet.task.common.event.InvoiceIssuedEvent;
import ru.ufanet.task.subscription.domain.BillingCalendar;
import ru.ufanet.task.subscription.domain.Invoice;
import ru.ufanet.task.subscription.domain.Subscription;
import ru.ufanet.task.subscription.outbox.OutboxWriter;
import ru.ufanet.task.subscription.repository.InvoiceRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Выставляет счета за активную подписку. Используется в двух местах одним и тем же
 * методом: сразу при активации (чтобы первый счёт появился без ожидания планировщика)
 * и из {@code BillingJob} — благодаря этому "догоняющая" выдача пропущенных счетов после
 * простоя приложения получается бесплатно, без отдельной ветки логики.
 *
 * <p>Не управляет транзакцией самостоятельно — работает в транзакции вызывающей стороны,
 * чтобы счёт, событие в outbox и продвижение даты следующего счёта фиксировались атомарно.
 */
@Component
public class InvoiceIssuer {

    private final InvoiceRepository invoiceRepository;
    private final OutboxWriter outboxWriter;
    private final BillingProperties billingProperties;
    private final Clock clock;

    public InvoiceIssuer(InvoiceRepository invoiceRepository, OutboxWriter outboxWriter, BillingProperties billingProperties, Clock clock) {
        this.invoiceRepository = invoiceRepository;
        this.outboxWriter = outboxWriter;
        this.billingProperties = billingProperties;
        this.clock = clock;
    }

    /**
     * Выставляет все счета, дата которых уже наступила ({@code nextInvoiceDate <= today}),
     * по одному счёту за каждый пропущенный расчётный период.
     *
     * @param subscription активная подписка
     * @param today        текущая дата
     * @return количество выставленных счетов
     */
    public int issueDueInvoices(Subscription subscription, LocalDate today) {
        int issuedCount = 0;
        while (!subscription.getNextInvoiceDate().isAfter(today)) {
            issueInvoice(subscription);
            issuedCount++;
        }
        return issuedCount;
    }

    private void issueInvoice(Subscription subscription) {
        LocalDate issuedAt = subscription.getNextInvoiceDate();
        BigDecimal amount = billingProperties.priceFor(subscription.getType());
        Invoice invoice = Invoice.issueFor(subscription, issuedAt, amount);
        invoiceRepository.save(invoice);

        outboxWriter.append("INVOICE", invoice.getId(), EventType.INVOICE_ISSUED, toEvent(invoice));

        subscription.advanceBillingCycle(BillingCalendar.nextInvoiceDate(issuedAt, subscription.getBillingDay()));
    }

    private InvoiceIssuedEvent toEvent(Invoice invoice) {
        return new InvoiceIssuedEvent(
                UUID.randomUUID(),
                clock.instant(),
                invoice.getId(),
                invoice.getUserId(),
                invoice.getSubscriptionId(),
                invoice.getSubscriptionType(),
                invoice.getAmount(),
                invoice.getIssuedAt(),
                invoice.getSubscriptionActivationDate()
        );
    }
}
