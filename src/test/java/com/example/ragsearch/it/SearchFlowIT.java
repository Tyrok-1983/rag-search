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

/** Полный цикл офлайн: загрузка документа, повторная загрузка через кэш, поиск. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class SearchFlowIT {

    @Autowired
    private TestRestTemplate restTemplate;

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", SharedPgVector.POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", SharedPgVector.POSTGRES::getUsername);
        registry.add("spring.datasource.password", SharedPgVector.POSTGRES::getPassword);
    }

    @Test
    void uploadThenSearchFindsIndexedDocument() {
        String content = "RAG search combines vector similarity with keyword retrieval. "
            + "Hybrid retrieval improves recall for rag search systems.";
        UploadResponse upload = upload("doc-1", content);

        assertThat(upload.chunksIndexed()).isGreaterThan(0);
        assertThat(upload.chunksReused()).isZero();

        ResponseEntity<SearchResponse> search = restTemplate.postForEntity(
            "/api/search", new SearchRequest("rag search", 5), SearchResponse.class);

        assertThat(search.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(search.getBody().degraded()).isFalse();
        assertThat(search.getBody().hits()).isNotEmpty();
        assertThat(search.getBody().hits().get(0).documentId()).isEqualTo("doc-1");
    }

    @Test
    void reUploadReusesCachedEmbeddings() {
        String content = "Caching embeddings avoids recomputing vectors on repeated uploads.";
        UploadResponse first = upload("doc-2", content);
        UploadResponse second = upload("doc-2", content);

        assertThat(second.chunksIndexed()).isEqualTo(first.chunksIndexed());
        assertThat(second.chunksReused()).isEqualTo(second.chunksIndexed());
    }

    private UploadResponse upload(String documentId, String content) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(content.getBytes(StandardCharsets.UTF_8)) {
            @Override
            public String getFilename() {
                return "doc.txt";
            }
        });
        body.add("documentId", documentId);
        ResponseEntity<UploadResponse> response = restTemplate.postForEntity(
            "/api/documents/upload", body, UploadResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return response.getBody();
    }
}
