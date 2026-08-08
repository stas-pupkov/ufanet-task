package ru.ufanet.task.subscription.billing;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.ufanet.task.common.domain.SubscriptionType;
import ru.ufanet.task.common.event.EventType;
import ru.ufanet.task.common.event.InvoiceIssuedEvent;
import ru.ufanet.task.subscription.domain.Invoice;
import ru.ufanet.task.subscription.domain.Subscription;
import ru.ufanet.task.subscription.outbox.OutboxWriter;
import ru.ufanet.task.subscription.repository.InvoiceRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class InvoiceIssuerTest {

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private OutboxWriter outboxWriter;

    private InvoiceIssuer invoiceIssuer;
    private Clock clock;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-03-15T00:00:00Z"), ZoneOffset.UTC);
        BillingProperties billingProperties = new BillingProperties(
                Map.of(SubscriptionType.BASIC, new BigDecimal("100"), SubscriptionType.PRO, new BigDecimal("200")),
                new BillingProperties.Job("0 0 3 * * *", 200)
        );
        invoiceIssuer = new InvoiceIssuer(invoiceRepository, outboxWriter, billingProperties, clock);
    }

    @Test
    void issuesSingleInvoiceWhenNextInvoiceDateIsToday() {
        LocalDate today = LocalDate.of(2026, 3, 15);
        // Подписка активирована сегодня — первый счёт положен сразу же, без ожидания следующего периода.
        Subscription subscription = Subscription.activate(1L, SubscriptionType.BASIC, today);

        int issued = invoiceIssuer.issueDueInvoices(subscription, today);

        assertThat(issued).isEqualTo(1);
        assertThat(subscription.getNextInvoiceDate()).isEqualTo(LocalDate.of(2026, 4, 15));

        ArgumentCaptor<Invoice> invoiceCaptor = ArgumentCaptor.forClass(Invoice.class);
        verify(invoiceRepository).save(invoiceCaptor.capture());
        Invoice savedInvoice = invoiceCaptor.getValue();
        assertThat(savedInvoice.getAmount()).isEqualTo(new BigDecimal("100"));
        assertThat(savedInvoice.getIssuedAt()).isEqualTo(today);
        assertThat(savedInvoice.getSubscriptionType()).isEqualTo(SubscriptionType.BASIC);

        ArgumentCaptor<InvoiceIssuedEvent> eventCaptor = ArgumentCaptor.forClass(InvoiceIssuedEvent.class);
        verify(outboxWriter).append(eq("INVOICE"), eq(savedInvoice.getId()), eq(EventType.INVOICE_ISSUED), eventCaptor.capture());
        assertThat(eventCaptor.getValue().amount()).isEqualTo(new BigDecimal("100"));
        assertThat(eventCaptor.getValue().userId()).isEqualTo(1L);
    }

    @Test
    void catchesUpMultipleMissedInvoicesInOneCall() {
        Subscription subscription = Subscription.activate(2L, SubscriptionType.PRO, LocalDate.of(2026, 1, 15));
        LocalDate today = LocalDate.of(2026, 3, 15);

        int issued = invoiceIssuer.issueDueInvoices(subscription, today);

        // Пропущено 3 расчётных периода: 15 января, 15 февраля, 15 марта.
        assertThat(issued).isEqualTo(3);
        assertThat(subscription.getNextInvoiceDate()).isEqualTo(LocalDate.of(2026, 4, 15));

        ArgumentCaptor<Invoice> invoiceCaptor = ArgumentCaptor.forClass(Invoice.class);
        verify(invoiceRepository, times(3)).save(invoiceCaptor.capture());
        List<LocalDate> issuedDates = invoiceCaptor.getAllValues().stream().map(Invoice::getIssuedAt).toList();
        assertThat(issuedDates).containsExactly(
                LocalDate.of(2026, 1, 15),
                LocalDate.of(2026, 2, 15),
                LocalDate.of(2026, 3, 15)
        );
        verify(outboxWriter, times(3)).append(eq("INVOICE"), any(UUID.class), eq(EventType.INVOICE_ISSUED), any(InvoiceIssuedEvent.class));
    }

    @Test
    void doesNothingWhenNextInvoiceDateIsInTheFuture() {
        Subscription subscription = Subscription.activate(3L, SubscriptionType.BASIC, LocalDate.of(2026, 4, 1));
        LocalDate today = LocalDate.of(2026, 3, 15);

        int issued = invoiceIssuer.issueDueInvoices(subscription, today);

        assertThat(issued).isEqualTo(0);
        verifyNoInteractions(invoiceRepository, outboxWriter);
    }
}
