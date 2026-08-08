package ru.ufanet.task.cache.api;

import ru.ufanet.task.cache.domain.UserProfileSnapshot;
import ru.ufanet.task.common.web.PageResponse;

import java.util.List;

public record UserProfileResponse(
        Long userId,
        List<ActiveSubscriptionResponse> activeSubscriptions,
        PageResponse<InvoiceResponse> invoices
) {

    public static UserProfileResponse from(Long userId, UserProfileSnapshot snapshot, int page, int size) {
        List<ActiveSubscriptionResponse> activeSubscriptions = snapshot.activeSubscriptions().stream()
                .map(ActiveSubscriptionResponse::from)
                .toList();
        List<InvoiceResponse> invoices = snapshot.invoices().content().stream()
                .map(InvoiceResponse::from)
                .toList();
        PageResponse<InvoiceResponse> invoicesPage = PageResponse.of(invoices, page, size, snapshot.invoices().totalElements());
        return new UserProfileResponse(userId, activeSubscriptions, invoicesPage);
    }
}
