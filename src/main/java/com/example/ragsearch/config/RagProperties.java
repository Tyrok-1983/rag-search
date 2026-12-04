package com.example.ragsearch.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Типизированные настройки RAG. Значения приходят из application.yml или env. */
@ConfigurationProperties(prefix = "rag")
public record RagProperties(Integer maxUploadMb, Integer llmTimeoutMs, Integer searchTopK) {

    public RagProperties {
        if (maxUploadMb != null && (maxUploadMb < 1 || maxUploadMb > 512)) {
            throw new IllegalArgumentException("rag.max-upload-mb must be between 1 and 512");
        }
        if (llmTimeoutMs != null && llmTimeoutMs < 200) {
            throw new IllegalArgumentException("rag.llm-timeout-ms must be >= 200");
        }
        if (searchTopK != null && (searchTopK < 1 || searchTopK > 100)) {
            throw new IllegalArgumentException("rag.search-top-k must be between 1 and 100");
        }
    }

    public int maxUploadMbOrDefault() {
        return maxUploadMb == null ? 25 : maxUploadMb;
    }

    public int llmTimeoutMsOrDefault() {
        return llmTimeoutMs == null ? 8000 : llmTimeoutMs;
    }

    public int searchTopKOrDefault() {
        return searchTopK == null ? 5 : searchTopK;
    }
}
