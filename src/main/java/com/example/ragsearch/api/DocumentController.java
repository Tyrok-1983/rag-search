package com.example.ragsearch.api;

import com.example.ragsearch.api.dto.UploadResponse;
import com.example.ragsearch.config.RagProperties;
import com.example.ragsearch.exception.DocumentTooLargeException;
import com.example.ragsearch.service.IndexingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Validated
@Tag(name = "Documents", description = "Загрузка и удаление документов")
public class DocumentController {

    private static final long BYTES_PER_MB = 1024L * 1024L;

    private final IndexingService indexingService;
    private final RagProperties ragProperties;

    public DocumentController(IndexingService indexingService, RagProperties ragProperties) {
        this.indexingService = indexingService;
        this.ragProperties = ragProperties;
    }

    @Operation(summary = "Загрузить документ в индекс")
    @ApiResponse(responseCode = "200", description = "Документ проиндексирован")
    @ApiResponse(responseCode = "413", description = "Файл больше лимита")
    @ApiResponse(responseCode = "422", description = "Не удалось прочитать документ")
    @PostMapping("/api/documents/upload")
    public UploadResponse upload(@RequestParam("file") MultipartFile file,
                                 @RequestParam @NotBlank String documentId) {
        long limitBytes = (long) ragProperties.maxUploadMbOrDefault() * BYTES_PER_MB;
        if (file.getSize() > limitBytes) {
            throw new DocumentTooLargeException(
                "file exceeds limit of " + ragProperties.maxUploadMbOrDefault() + " MB");
        }
        return indexingService.index(file, documentId);
    }

    @Operation(summary = "Удалить документ из индекса")
    @DeleteMapping("/api/documents/{documentId}")
    public ResponseEntity<Void> delete(@PathVariable String documentId) {
        indexingService.delete(documentId);
        return ResponseEntity.noContent().build();
    }
}
