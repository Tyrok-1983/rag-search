package com.example.ragsearch.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Один результат поиска. */
@Schema(description = "Один результат поиска")
public record SearchHit(
    @Schema(description = "Текст чанка") String content,
    @Schema(description = "Идентификатор документа") String documentId,
    @Schema(description = "Релевантность от 0 до 1") double score) {
}
