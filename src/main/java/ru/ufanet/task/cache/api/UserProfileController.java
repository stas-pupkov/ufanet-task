package ru.ufanet.task.cache.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.ufanet.task.cache.domain.UserProfileSnapshot;
import ru.ufanet.task.cache.service.UserProfileService;

@RestController
@RequestMapping("/api/v1/users/{userId}")
@Validated
public class UserProfileController {

    private final UserProfileService userProfileService;

    public UserProfileController(UserProfileService userProfileService) {
        this.userProfileService = userProfileService;
    }

    /**
     * Возвращает активные подписки пользователя и постраничный список выставленных счетов.
     *
     * @param userId идентификатор пользователя
     * @param page   номер страницы счетов, начиная с 0
     * @param size   размер страницы (от 1 до 100)
     * @return профиль пользователя
     */
    @GetMapping
    public UserProfileResponse getUserProfile(@PathVariable Long userId,
                                               @RequestParam(defaultValue = "0") @Min(0) int page,
                                               @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        UserProfileSnapshot snapshot = userProfileService.getUserProfile(userId, page, size);
        return UserProfileResponse.from(userId, snapshot, page, size);
    }
}
