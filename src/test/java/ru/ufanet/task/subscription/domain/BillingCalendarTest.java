package ru.ufanet.task.subscription.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class BillingCalendarTest {

    @Test
    void anchorDayReturnsDayOfMonthOfActivationDate() {
        assertThat(BillingCalendar.anchorDay(LocalDate.of(2026, 1, 31))).isEqualTo(31);
        assertThat(BillingCalendar.anchorDay(LocalDate.of(2026, 3, 5))).isEqualTo(5);
    }

    @ParameterizedTest(name = "{0} + якорь {1} день -> {2}")
    @CsvSource({
            // Активация 31 января: якорь восстанавливается в марте, а не съезжает на 28-е навсегда.
            "2026-01-31, 31, 2026-02-28",
            "2026-02-28, 31, 2026-03-31",
            // Тот же переход в високосный год.
            "2024-01-31, 31, 2024-02-29",
            "2024-02-29, 31, 2024-03-31",
            // Якорь 30-е число в феврале (28/29 дней).
            "2026-01-30, 30, 2026-02-28",
            "2024-01-30, 30, 2024-02-29",
            // Обычный переход без клэмпинга.
            "2026-03-15, 15, 2026-04-15",
            // Переход через границу года.
            "2026-12-31, 31, 2027-01-31"
    })
    void nextInvoiceDateHandlesShorterMonthsAndRestoresAnchorAfterwards(LocalDate previousInvoiceDate, int billingDay, LocalDate expected) {
        assertThat(BillingCalendar.nextInvoiceDate(previousInvoiceDate, billingDay)).isEqualTo(expected);
    }
}
