package ru.ufanet.task.subscription.billing;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import ru.ufanet.task.common.domain.SubscriptionType;

import java.math.BigDecimal;
import java.util.Map;

@Validated
@ConfigurationProperties(prefix = "app.billing")
public record BillingProperties(
        @NotEmpty Map<SubscriptionType, @NotNull @Positive BigDecimal> prices,
        @Valid @NotNull Job job
) {

    public BillingProperties {
        for (SubscriptionType type : SubscriptionType.values()) {
            if (!prices.containsKey(type)) {
                throw new IllegalStateException("В конфигурации не задана цена для подписки " + type);
            }
        }
    }

    public BigDecimal priceFor(SubscriptionType type) {
        return prices.get(type);
    }

    public record Job(
            @NotBlank String cron,
            @Positive int batchSize
    ) {
    }
}
