package com.example.ragsearch.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** Ответ на поисковый запрос. */
@Schema(description = "Ответ на поисковый запрос")
public record SearchResponse(
    @Schema(description = "Найденные чанки") List<SearchHit> hits,
    @Schema(description = "true, если LLM недоступна и сработала деградация") boolean degraded,
    @Schema(description = "Переписанный запрос, null при деградации") String rewrittenQuery) {
}
