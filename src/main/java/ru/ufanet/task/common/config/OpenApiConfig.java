package ru.ufanet.task.common.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "Ufanet Task API",
        version = "v1",
        description = "Сервис управления подписками и кэш-сервис информации о пользователе"
))
public class OpenApiConfig {
}
