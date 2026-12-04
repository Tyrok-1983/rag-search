package com.example.ragsearch;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.ragsearch.api.GlobalExceptionHandler;
import com.example.ragsearch.api.dto.ApiError;
import com.example.ragsearch.exception.DocumentParseException;
import com.example.ragsearch.exception.DocumentTooLargeException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

/** Единый конверт ошибок: стабильные коды, без утечки внутренних деталей. */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/search");

    @Test
    void documentTooLargeMapsTo413() {
        ResponseEntity<ApiError> response =
            handler.handleTooLarge(new DocumentTooLargeException("too big"), request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        assertThat(response.getBody().code()).isEqualTo("DOCUMENT_TOO_LARGE");
    }

    @Test
    void documentNotReadableMapsTo422() {
        ResponseEntity<ApiError> response =
            handler.handleDocumentNotReadable(new DocumentParseException("cannot parse"), request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(response.getBody().code()).isEqualTo("DOCUMENT_NOT_READABLE");
    }

    @Test
    void storageFailureMapsTo503() {
        ResponseEntity<ApiError> response =
            handler.handleStorage(new DataAccessResourceFailureException("db down"), request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody().code()).isEqualTo("STORAGE_UNAVAILABLE");
    }

    @Test
    void unexpectedErrorHidesDetails() {
        ResponseEntity<ApiError> response = handler.handleUnexpected(new RuntimeException("secret"), request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().message()).doesNotContain("secret");
        assertThat(response.getBody().code()).isEqualTo("INTERNAL_ERROR");
    }
}
