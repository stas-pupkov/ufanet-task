package ru.ufanet.task.subscription.api;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.ufanet.task.common.domain.SubscriptionType;
import ru.ufanet.task.subscription.domain.Subscription;
import ru.ufanet.task.subscription.service.SubscriptionService;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/users/{userId}/subscriptions")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    public SubscriptionController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    /**
     * Активирует подписку пользователя.
     *
     * @param userId  идентификатор пользователя
     * @param request тип подписки и дата активации
     * @return созданная подписка
     */
    @PostMapping
    public ResponseEntity<SubscriptionResponse> activate(@PathVariable Long userId,
                                                           @Valid @RequestBody ActivateSubscriptionRequest request) {
        Subscription subscription = subscriptionService.activate(userId, request.type(), request.activationDate());
        URI location = URI.create("/api/v1/users/%d/subscriptions/%s".formatted(userId, subscription.getType()));
        return ResponseEntity.created(location).body(SubscriptionResponse.from(subscription));
    }

    /**
     * Деактивирует активную подписку пользователя указанного типа.
     *
     * @param userId идентификатор пользователя
     * @param type   тип подписки
     */
    @DeleteMapping("/{type}")
    public ResponseEntity<Void> deactivate(@PathVariable Long userId, @PathVariable SubscriptionType type) {
        subscriptionService.deactivate(userId, type);
        return ResponseEntity.noContent().build();
    }
}
