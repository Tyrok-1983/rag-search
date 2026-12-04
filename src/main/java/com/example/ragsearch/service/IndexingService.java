package com.example.ragsearch.service;

import com.example.ragsearch.api.dto.UploadResponse;
import com.example.ragsearch.config.RagProperties;
import com.example.ragsearch.exception.DocumentParseException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.retry.Retry;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** Индексация: Tika, чанкование, кэш эмбеддингов, запись в pgvector. */
@Service
public class IndexingService {

    private record ReusedChunk(String content, float[] vector, int index) {
    }

    private final VectorStore vectorStore;
    private final EmbeddingModel embeddingModel;
    private final JdbcTemplate jdbcTemplate;
    private final EmbeddingCacheService embeddingCache;
    private final RagProperties ragProperties;
    private final Retry llmRetry;
    private final MeterRegistry meterRegistry;
    private final ObjectMapper objectMapper;
    private final String tableName;
    private final Tika tika = new Tika();

    public IndexingService(VectorStore vectorStore, EmbeddingModel embeddingModel,
                           JdbcTemplate jdbcTemplate, EmbeddingCacheService embeddingCache,
                           RagProperties ragProperties, Retry llmRetry, MeterRegistry meterRegistry,
                           ObjectMapper objectMapper,
                           @Value("${rag.table-name:rag_chunks}") String tableName) {
        this.vectorStore = vectorStore;
        this.embeddingModel = embeddingModel;
        this.jdbcTemplate = jdbcTemplate;
        this.embeddingCache = embeddingCache;
        this.ragProperties = ragProperties;
        this.llmRetry = llmRetry;
        this.meterRegistry = meterRegistry;
        this.objectMapper = objectMapper;
        this.tableName = tableName;
    }

    public UploadResponse index(MultipartFile file, String documentId) {
        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            UploadResponse response = doIndex(file, documentId);
            sample.stop(meterRegistry.timer("rag_index_time"));
            return response;
        } catch (RuntimeException e) {
            sample.stop(meterRegistry.timer("rag_index_time"));
            throw e;
        }
    }

    public void delete(String documentId) {
        jdbcTemplate.update("DELETE FROM " + tableName + " WHERE metadata->>'document_id' = ?", documentId);
        jdbcTemplate.update("DELETE FROM rag_embedding_cache WHERE document_id = ?", documentId);
    }

    private UploadResponse doIndex(MultipartFile file, String documentId) {
        String text = extract(file);
        List<Document> chunks = new TokenTextSplitter().apply(List.of(new Document(text)));
        jdbcTemplate.update("DELETE FROM " + tableName + " WHERE metadata->>'document_id' = ?", documentId);

        List<Document> toCompute = new ArrayList<>();
        List<ReusedChunk> reused = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            String chunk = chunks.get(i).getText();
            String hash = sha256(chunk);
            Optional<float[]> cached = embeddingCache.get(documentId, hash);
            if (cached.isPresent()) {
                reused.add(new ReusedChunk(chunk, cached.get(), i));
                meterRegistry.counter("rag_index_chunks_reused_total").increment();
            } else {
                float[] vector = Retry.decorateSupplier(llmRetry, () -> embeddingModel.embed(chunk)).get();
                embeddingCache.put(documentId, hash, vector);
                toCompute.add(new Document(chunk, Map.of("document_id", documentId, "chunk_index", i)));
                meterRegistry.counter("rag_index_chunks_computed_total").increment();
            }
        }
        if (!toCompute.isEmpty()) {
            vectorStore.add(toCompute);
        }
        for (ReusedChunk entry : reused) {
            insertDirect(documentId, entry.content(), entry.vector(), entry.index());
        }
        return new UploadResponse(chunks.size(), reused.size());
    }

    private String extract(MultipartFile file) {
        String text;
        try (InputStream in = file.getInputStream()) {
            text = tika.parseToString(in).trim();
        } catch (IOException | TikaException e) {
            throw new DocumentParseException("failed to parse document", e);
        }
        if (text.isEmpty()) {
            throw new DocumentParseException("document contains no extractable text");
        }
        return text;
    }

    private void insertDirect(String documentId, String content, float[] vector, int index) {
        try {
            String metadata = objectMapper.writeValueAsString(
                Map.of("document_id", documentId, "chunk_index", index));
            jdbcTemplate.update(
                "INSERT INTO " + tableName + " (id, content, metadata, embedding) VALUES (?, ?, ?::json, ?::vector)",
                UUID.randomUUID(), content, metadata, EmbeddingCacheService.toVectorLiteral(vector));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("failed to serialize chunk metadata", e);
        }
    }

    private String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
