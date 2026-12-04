package com.example.ragsearch.service;

import com.example.ragsearch.api.dto.SearchHit;
import com.example.ragsearch.api.dto.SearchResponse;
import com.example.ragsearch.config.RagProperties;
import io.github.resilience4j.retry.Retry;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

/** Поиск: базовый векторный запрос плюс переписанный LLM, слияние RRF, деградация при отказе LLM. */
@Service
public class SearchService {

    private final VectorStore vectorStore;
    private final QueryRewriteService queryRewriteService;
    private final RagProperties ragProperties;
    private final Retry llmRetry;
    private final MeterRegistry meterRegistry;

    public SearchService(VectorStore vectorStore, QueryRewriteService queryRewriteService,
                         RagProperties ragProperties, Retry llmRetry, MeterRegistry meterRegistry) {
        this.vectorStore = vectorStore;
        this.queryRewriteService = queryRewriteService;
        this.ragProperties = ragProperties;
        this.llmRetry = llmRetry;
        this.meterRegistry = meterRegistry;
    }

    public SearchResponse search(String query, Integer topK) {
        // Нормализация: обрезка краёв и схлопывание пробелов — стабилизирует эмбеддинг и кэш ключей
        String normalized = query == null ? "" : query.strip().replaceAll("\\s+", " ");
        int limit = topK != null ? topK : ragProperties.searchTopKOrDefault();
        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            List<Document> base = vectorStore.similaritySearch(
                SearchRequest.builder().query(normalized).topK(limit).build());
            String rewritten = rewriteWithFallback(normalized);
            boolean degraded = rewritten == null;
            List<Document> merged = Fusion.rrf(base, rewrittenHits(rewritten, limit, normalized), limit);
            sample.stop(meterRegistry.timer("rag_search_time"));
            return new SearchResponse(toHits(merged), degraded, rewritten);
        } catch (RuntimeException e) {
            sample.stop(meterRegistry.timer("rag_search_time"));
            throw e;
        }
    }


    private List<Document> rewrittenHits(String rewritten, int limit, String original) {
        if (rewritten == null || rewritten.isBlank() || rewritten.equalsIgnoreCase(original)) {
            return List.of();
        }
        return vectorStore.similaritySearch(
            SearchRequest.builder().query(rewritten).topK(limit).build());
    }

    private String rewriteWithFallback(String query) {
        try {
            return CompletableFuture
                .supplyAsync(() -> Retry.decorateSupplier(llmRetry,
                    () -> queryRewriteService.rewrite(query)).get())
                .get(ragProperties.llmTimeoutMsOrDefault(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return degraded();
        } catch (ExecutionException | TimeoutException e) {
            return degraded();
        }
    }

    private String degraded() {
        meterRegistry.counter("rag_rewrites_degraded_total").increment();
        return null;
    }

    private List<SearchHit> toHits(List<Document> documents) {
        List<SearchHit> hits = new ArrayList<>();
        for (Document d : documents) {
            Object documentId = d.getMetadata().getOrDefault("document_id", "");
            double score = d.getScore() == null ? 0.0 : d.getScore();
            hits.add(new SearchHit(d.getText(), String.valueOf(documentId), score));
        }
        return hits;
    }
}
