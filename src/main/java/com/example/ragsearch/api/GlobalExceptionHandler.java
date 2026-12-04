package com.example.ragsearch.api;

import com.example.ragsearch.api.dto.ApiError;
import com.example.ragsearch.exception.DocumentParseException;
import com.example.ragsearch.exception.DocumentTooLargeException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/** Единая обработка ошибок: стабильные коды, без утечки внутренних деталей. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException e,
                                                     HttpServletRequest request) {
        List<String> details = e.getBindingResult().getFieldErrors().stream()
            .map(f -> f.getField() + ": " + f.getDefaultMessage())
            .toList();
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "request validation failed", request, details);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiError> handleMissingParameter(MissingServletRequestParameterException e,
                                                           HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
            "missing parameter: " + e.getParameterName(), request, List.of());
    }

    @ExceptionHandler({DocumentTooLargeException.class, MaxUploadSizeExceededException.class})
    public ResponseEntity<ApiError> handleTooLarge(RuntimeException e, HttpServletRequest request) {
        return build(HttpStatus.PAYLOAD_TOO_LARGE, "DOCUMENT_TOO_LARGE", safeMessage(e), request, List.of());
    }

    @ExceptionHandler(DocumentParseException.class)
    public ResponseEntity<ApiError> handleDocumentNotReadable(DocumentParseException e,
                                                              HttpServletRequest request) {
        return build(HttpStatus.UNPROCESSABLE_ENTITY, "DOCUMENT_NOT_READABLE", safeMessage(e), request, List.of());
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ApiError> handleStorage(DataAccessException e, HttpServletRequest request) {
        return build(HttpStatus.SERVICE_UNAVAILABLE, "STORAGE_UNAVAILABLE",
            "storage is temporarily unavailable", request, List.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception e, HttpServletRequest request) {
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "unexpected error", request, List.of());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException e,
                                                         HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "malformed request body", request, List.of());
    }


    private String safeMessage(RuntimeException e) {
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
    }

    private ResponseEntity<ApiError> build(HttpStatus status, String code, String message,
                                           HttpServletRequest request, List<String> details) {
        return ResponseEntity.status(status)
            .body(ApiError.of(request.getRequestURI(), code, message, details));
    }
}
