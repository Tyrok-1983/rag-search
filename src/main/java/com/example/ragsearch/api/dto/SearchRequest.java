package com.example.ragsearch.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Тело запроса поиска: текст запроса идёт в теле, а не в URL — не попадает в access-логи и прокси.
 */
@Schema(description = "Параметры поиска")
public record SearchRequest(
    @Schema(description = "Поисковый запрос", requiredMode = Schema.RequiredMode.REQUIRED,
        example = "как сбросить пароль")
    @NotBlank
    @Size(max = 2000, message = "query must be at most 2000 characters")
    String query,
    @Schema(description = "Количество результатов (1–100); если не указано — берётся из конфигурации")
    @Min(1)
    @Max(100)
    Integer topK) {
}
