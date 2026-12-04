package com.example.ragsearch.api;

import com.example.ragsearch.api.dto.SearchRequest;
import com.example.ragsearch.api.dto.SearchResponse;
import com.example.ragsearch.service.SearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Search", description = "Векторный поиск с перефразированием запроса")
public class SearchController {

    private final SearchService searchService;

    public SearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    @Operation(summary = "Поиск по документам",
        description = "Текст запроса передаётся в теле запроса, а не в URL: access-логи, "
            + "прокси и браузер не сохраняют содержимое поиска")
    @ApiResponse(responseCode = "200", description = "Результаты поиска")
    @ApiResponse(responseCode = "400", description = "Невалидное или некорректное тело запроса")
    @ApiResponse(responseCode = "503", description = "Хранилище недоступно")
    @PostMapping("/api/search")
    public SearchResponse search(@Valid @RequestBody SearchRequest request) {
        return searchService.search(request.query(), request.topK());
    }
}
