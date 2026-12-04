package com.example.ragsearch.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Результат индексации документа. */
@Schema(description = "Результат индексации документа")
public record UploadResponse(
    @Schema(description = "Сколько чанков проиндексировано") int chunksIndexed,
    @Schema(description = "Сколько чанков переиспользовано из кэша") int chunksReused) {
}
