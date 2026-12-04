package com.example.ragsearch.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** Единый конверт ошибок API. */
@Schema(description = "Единый формат ошибки API")
public record ApiError(
    @Schema(description = "Момент возникновения ошибки") Instant timestamp,
    @Schema(description = "Путь запроса") String path,
    @Schema(description = "Стабильный код ошибки") String code,
    @Schema(description = "Человекочитаемое сообщение") String message,
    @Schema(description = "Детали, например ошибки валидации") List<String> details) {

    public static ApiError of(String path, String code, String message, List<String> details) {
        return new ApiError(Instant.now(), path, code, message, details);
    }
}
