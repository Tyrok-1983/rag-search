package com.example.ragsearch.it;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.ragsearch.api.dto.SearchRequest;
import com.example.ragsearch.api.dto.SearchResponse;
import com.example.ragsearch.api.dto.UploadResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

/**
 * Деградация в реальном контексте: Ollama указывает на мёртвый порт,
 * приложение возвращает векторные результаты с пометкой degraded.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class DegradationIT {

    @Autowired
    private TestRestTemplate restTemplate;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", SharedPgVector.POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", SharedPgVector.POSTGRES::getUsername);
        registry.add("spring.datasource.password", SharedPgVector.POSTGRES::getPassword);
        registry.add("spring.ai.ollama.base-url", () -> "http://localhost:1");
        registry.add("rag.llm-timeout-ms", () -> "200");
    }

    @Test
    void searchDegradesGracefullyWhenLlmIsDown() {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(
            "vector search keeps working while the language model is offline.".getBytes(StandardCharsets.UTF_8)) {
            @Override
            public String getFilename() {
                return "doc.txt";
            }
        });
        body.add("documentId", "doc-deg");
        ResponseEntity<UploadResponse> upload = restTemplate.postForEntity(
            "/api/documents/upload", body, UploadResponse.class);
        assertThat(upload.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<SearchResponse> search = restTemplate.postForEntity(
            "/api/search", new SearchRequest("rag search", 5), SearchResponse.class);

        assertThat(search.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(search.getBody().degraded()).isTrue();
        assertThat(search.getBody().hits()).isNotEmpty();
        assertThat(search.getBody().rewrittenQuery()).isNull();
    }
}
