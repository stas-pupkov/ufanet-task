package ru.ufanet.task.subscription.domain;

import java.time.LocalDate;

/**
 * Расчёт дат ежемесячного биллинга по "якорному" дню месяца.
 *
 * <p>Якорный день фиксируется в момент активации подписки и хранится отдельно от даты
 * последнего счёта. Это принципиально: если считать следующую дату как "+1 месяц от
 * предыдущего счёта", после февраля якорь съедет на 28-е число навсегда. Здесь же
 * подписка, активированная 31 января, выставляет счета 31 января, 28 (или 29) февраля,
 * а затем снова 31 марта — якорь восстанавливается, как только в месяце достаточно дней.
 */
public final class BillingCalendar {

    private BillingCalendar() {
    }

    /**
     * Определяет якорный день месяца для подписки, активированной в указанную дату.
     *
     * @param activationDate дата активации подписки
     * @return день месяца (1-31), к которому привязано выставление счетов
     */
    public static int anchorDay(LocalDate activationDate) {
        return activationDate.getDayOfMonth();
    }

    /**
     * Вычисляет дату следующего счёта после указанной, с учётом якорного дня месяца.
     *
     * @param previousInvoiceDate дата предыдущего выставленного счёта
     * @param billingDay          якорный день месяца подписки
     * @return дата следующего счёта
     */
    public static LocalDate nextInvoiceDate(LocalDate previousInvoiceDate, int billingDay) {
        LocalDate nextMonth = previousInvoiceDate.plusMonths(1);
        int dayInBounds = Math.min(billingDay, nextMonth.lengthOfMonth());
        return nextMonth.withDayOfMonth(dayInBounds);
    }
}
