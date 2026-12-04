package com.example.ragsearch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.ragsearch.api.dto.UploadResponse;
import com.example.ragsearch.config.RagProperties;
import com.example.ragsearch.service.EmbeddingCacheService;
import com.example.ragsearch.service.IndexingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.retry.Retry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

/** Ключевой тест кэша: повторная индексация не пересчитывает векторы. */
class CacheAwareIndexingTest {

    @Test
    void cacheHitsSkipEmbeddingComputation() throws Exception {
        VectorStore vectorStore = mock(VectorStore.class);
        EmbeddingModel embeddingModel = mock(EmbeddingModel.class);
        when(embeddingModel.embed(ArgumentMatchers.anyString())).thenReturn(new float[768]);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        EmbeddingCacheService cache = mock(EmbeddingCacheService.class);
        RagProperties props = new RagProperties(null, null, null);
        IndexingService service = new IndexingService(vectorStore, embeddingModel, jdbcTemplate, cache, props,
                Retry.ofDefaults("test"), new SimpleMeterRegistry(), new ObjectMapper(), "rag_chunks");
        MockMultipartFile file = new MockMultipartFile("file", "doc.txt", "text/plain",
                "hello world of rag search".getBytes(StandardCharsets.UTF_8));

        when(cache.get(anyString(), anyString())).thenReturn(Optional.empty());
        UploadResponse first = service.index(file, "doc-1");

        assertThat(first.chunksIndexed()).isGreaterThan(0);
        assertThat(first.chunksReused()).isZero();
        verify(embeddingModel, atLeastOnce()).embed(anyString());
        verify(cache, times(first.chunksIndexed())).put(eq("doc-1"), anyString(), anyVarargs());
        verify(jdbcTemplate).update(contains("DELETE FROM rag_chunks"), eq("doc-1"));

        clearInvocations(embeddingModel);
        when(cache.get(anyString(), anyString())).thenReturn(Optional.of(new float[768]));
        UploadResponse second = service.index(file, "doc-1");

        assertThat(second.chunksIndexed()).isEqualTo(first.chunksIndexed());
        assertThat(second.chunksReused()).isEqualTo(second.chunksIndexed());
        verify(embeddingModel, never()).embed(anyString());
        verify(cache, times(first.chunksIndexed())).put(eq("doc-1"), anyString(), anyVarargs());
    }

    private static float[] anyVarargs() {
        return ArgumentMatchers.argThat(v -> v != null && v.length == 768);
    }
}
