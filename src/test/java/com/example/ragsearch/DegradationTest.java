package com.example.ragsearch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.ragsearch.api.dto.SearchResponse;
import com.example.ragsearch.config.RagProperties;
import com.example.ragsearch.service.QueryRewriteService;
import com.example.ragsearch.service.SearchService;
import io.github.resilience4j.retry.Retry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

/** Деградация: LLM недоступна, поиск продолжается чисто векторным путём. */
class DegradationTest {

    @Test
    void llmFailureDegradesToVectorSearch() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        VectorStore vectorStore = mock(VectorStore.class);
        when(vectorStore.similaritySearch(anySearchRequest())).thenReturn(
            List.of(new Document("chunk about cats", Map.of("document_id", "doc-1"))));
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.call(anyString())).thenThrow(new RuntimeException("llm down"));
        SearchService service = new SearchService(vectorStore, new QueryRewriteService(chatModel),
            new RagProperties(null, null, null), Retry.ofDefaults("test"), registry);

        SearchResponse response = service.search("cats", 5);

        assertThat(response.degraded()).isTrue();
        assertThat(response.hits()).hasSize(1);
        assertThat(response.rewrittenQuery()).isNull();
        assertThat(registry.counter("rag_rewrites_degraded_total").count()).isEqualTo(1.0);
    }

    @Test
    void slowLlmTimesOutAndDegrades() {
        VectorStore vectorStore = mock(VectorStore.class);
        when(vectorStore.similaritySearch(anySearchRequest())).thenReturn(List.of(new Document("slow case")));
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.call(anyString())).thenAnswer(inv -> {
            Thread.sleep(2000);
            return "rewritten";
        });
        SearchService service = new SearchService(vectorStore, new QueryRewriteService(chatModel),
            new RagProperties(null, 200, null), Retry.ofDefaults("test"), new SimpleMeterRegistry());

        SearchResponse response = service.search("slow case", 5);

        assertThat(response.degraded()).isTrue();
        assertThat(response.hits()).hasSize(1);
    }

    private static SearchRequest anySearchRequest() {
        return ArgumentMatchers.any(SearchRequest.class);
    }
}
